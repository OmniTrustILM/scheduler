package com.otilm.scheduler.messaging;

import com.otilm.api.model.scheduler.SchedulerJobExecutionMessage;
import com.otilm.scheduler.messaging.configuration.MessagingProperties;
import org.slf4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.JmsException;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessagePostProcessor;
import org.springframework.jms.support.converter.MessageConversionException;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.BackOffExecution;
import org.springframework.util.backoff.ExponentialBackOff;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * Sends the message of a fired job to Core. A failed send is retried: a broker without failover can close the pooled
 * connection under it, and a Service Bus send fails when a reconnect outlasts the send timeout or a new connection
 * cannot be opened. Each retry borrows a connection from the pool again, which replaces one that has failed.
 */
@Component
public class JmsMessageProducer {
    private static final Logger logger = getLogger(JmsMessageProducer.class);

    /**
     * With Service Bus an attempt on an open connection waits about the send timeout for a reconnect. An attempt that
     * has to connect, including the reconnect a waiting send depends on, can take Qpid's connect timeouts instead: up
     * to 60 seconds for TCP and 15 for AMQP when the broker drops packets.
     */
    static final BackOff SEND_BACK_OFF = sendBackOff();

    private final JmsTemplate jmsTemplate;
    private final MessagePostProcessor messagePostProcessor;
    private final MessagingProperties messagingProperties;
    private final BackOff sendBackOff;

    @Autowired
    public JmsMessageProducer(JmsTemplate jmsTemplate, MessagePostProcessor messagePostProcessor,
            MessagingProperties messagingProperties) {
        this(jmsTemplate, messagePostProcessor, messagingProperties, SEND_BACK_OFF);
    }

    JmsMessageProducer(JmsTemplate jmsTemplate, MessagePostProcessor messagePostProcessor,
            MessagingProperties messagingProperties, BackOff sendBackOff) {
        this.jmsTemplate = jmsTemplate;
        this.messagePostProcessor = messagePostProcessor;
        this.messagingProperties = messagingProperties;
        this.sendBackOff = sendBackOff;
    }

    /**
     * @throws JmsException the last failure, once every attempt has failed; a failed send, such as one that timed out,
     * may still have reached the broker
     */
    public void sendMessage(final SchedulerJobExecutionMessage schedulerExecutionMessage) {
        final String destination = messagingProperties.producerDestination();
        final String jobName = schedulerExecutionMessage.getJobName();
        if (logger.isDebugEnabled()) {
            logger.debug("Sending message to: {}", destination);
        }
        BackOffExecution backOff = sendBackOff.start();
        for (int attempt = 1;; attempt++) {
            try {
                jmsTemplate.convertAndSend(destination, schedulerExecutionMessage, messagePostProcessor);
                return;
            } catch (JmsException e) {
                long backOffMillis = e instanceof MessageConversionException
                        ? BackOffExecution.STOP
                        : backOff.nextBackOff();
                if (backOffMillis == BackOffExecution.STOP) {
                    throw logFinalSendFailure(jobName, attempt, e);
                }
                logger
                        .warn("Could not send the message of job {} (attempt {}), retrying in {} ms: {}", jobName,
                                attempt, backOffMillis, e.getMostSpecificCause().getMessage());
                try {
                    Thread.sleep(backOffMillis);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    e.addSuppressed(interrupted);
                    throw logFinalSendFailure(jobName, attempt, e);
                }
            }
        }
    }

    private static JmsException logFinalSendFailure(String jobName, int attempts, JmsException lastFailure) {
        logger
                .error("Gave up sending the message of job {} after attempt {}: {}", jobName, attempts,
                        lastFailure.getMostSpecificCause().getMessage());
        return lastFailure;
    }

    private static BackOff sendBackOff() {
        ExponentialBackOff backOff = new ExponentialBackOff(1000, 2);
        backOff.setMaxAttempts(2);
        return backOff;
    }
}
