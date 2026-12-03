package com.otilm.scheduler.messaging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.otilm.api.model.scheduler.SchedulerJobExecutionMessage;
import com.otilm.scheduler.messaging.configuration.MessagingProperties;
import jakarta.jms.JMSException;
import java.util.ArrayList;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.jms.UncategorizedJmsException;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessagePostProcessor;
import org.springframework.jms.support.converter.MessageConversionException;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.BackOffExecution;
import org.springframework.util.backoff.FixedBackOff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class JmsMessageProducerTest {

    private static final String DESTINATION = "/exchanges/ilm/scheduler";
    private static final String JOB_NAME = "certificateDiscovery";
    private static final BackOff TWO_RETRIES_WITHOUT_WAITING = new FixedBackOff(0, 2);

    @Mock
    private JmsTemplate jmsTemplate;

    @Mock
    private MessagePostProcessor messagePostProcessor;

    private final MessagingProperties messagingProperties = new MessagingProperties(
            MessagingProperties.BrokerType.RABBITMQ, "amqp://localhost:5672", null, null, "user", "pass", null, "ilm",
            new MessagingProperties.RoutingKey("scheduler"), null, null);

    private final SchedulerJobExecutionMessage message = new SchedulerJobExecutionMessage(JOB_NAME,
            "com.otilm.core.tasks.DiscoveryTask");

    private Logger producerLogger;
    private ListAppender<ILoggingEvent> logAppender;

    @BeforeEach
    void setUp() {
        producerLogger = (Logger) LoggerFactory.getLogger(JmsMessageProducer.class);
        logAppender = new ListAppender<>();
        logAppender.start();
        producerLogger.addAppender(logAppender);
    }

    @AfterEach
    void detachLogAppender() {
        producerLogger.detachAppender(logAppender);
        logAppender.stop();
    }

    @Test
    void sendsTheMessageOnce_whenTheSendSucceeds() {
        // given
        var producer = new JmsMessageProducer(jmsTemplate, messagePostProcessor, messagingProperties);

        // when
        producer.sendMessage(message);

        // then
        verify(jmsTemplate).convertAndSend(DESTINATION, message, messagePostProcessor);
    }

    @Test
    void sendsAgain_whenASendFails() {
        // given
        doThrow(new UncategorizedJmsException("connection closed by the broker"))
                .doNothing()
                .when(jmsTemplate)
                .convertAndSend(DESTINATION, message, messagePostProcessor);
        var producer = createProducer(TWO_RETRIES_WITHOUT_WAITING);

        // when
        producer.sendMessage(message);

        // then
        verify(jmsTemplate, times(2)).convertAndSend(DESTINATION, message, messagePostProcessor);
    }

    @Test
    void throwsTheLastFailureAndLogsTheJobName_whenEveryAttemptFails() {
        // given
        var lastFailure = new UncategorizedJmsException("broker unreachable, third time");
        doThrow(new UncategorizedJmsException("broker unreachable"))
                .doThrow(new UncategorizedJmsException("broker unreachable, again"))
                .doThrow(lastFailure)
                .when(jmsTemplate)
                .convertAndSend(DESTINATION, message, messagePostProcessor);
        var producer = createProducer(TWO_RETRIES_WITHOUT_WAITING);

        // when
        ThrowingCallable send = () -> producer.sendMessage(message);

        // then
        assertThatThrownBy(send).isSameAs(lastFailure);
        verify(jmsTemplate, times(3)).convertAndSend(DESTINATION, message, messagePostProcessor);
        assertThat(logMessages(Level.ERROR)).singleElement().asString().contains(JOB_NAME);
    }

    @Test
    void logsTheBrokerFailureInsteadOfSpringsGenericText_whenSendsFail() {
        // given — Spring wraps a JMSException it has no specific type for under a fixed, generic message
        var brokerFailure = new UncategorizedJmsException(new JMSException("Connection refused: ns:5671"));
        doThrow(brokerFailure).when(jmsTemplate).convertAndSend(DESTINATION, message, messagePostProcessor);
        var producer = createProducer(TWO_RETRIES_WITHOUT_WAITING);

        // when
        ThrowingCallable send = () -> producer.sendMessage(message);

        // then
        assertThatThrownBy(send).isSameAs(brokerFailure);
        assertThat(logMessages(Level.WARN))
                .hasSize(2)
                .allSatisfy(warning -> assertThat(warning).contains("Connection refused: ns:5671"));
        assertThat(logMessages(Level.ERROR)).singleElement().asString().contains("Connection refused: ns:5671");
    }

    @Test
    void doesNotSendAgain_whenTheMessageCannotBeConverted() {
        // given
        var conversionFailure = new MessageConversionException("not serializable");
        doThrow(conversionFailure).when(jmsTemplate).convertAndSend(DESTINATION, message, messagePostProcessor);
        var producer = createProducer(TWO_RETRIES_WITHOUT_WAITING);

        // when
        ThrowingCallable send = () -> producer.sendMessage(message);

        // then
        assertThatThrownBy(send).isSameAs(conversionFailure);
        verify(jmsTemplate, times(1)).convertAndSend(DESTINATION, message, messagePostProcessor);
        assertThat(logMessages(Level.ERROR)).singleElement().asString().contains(JOB_NAME);
    }

    @Test
    void stopsSendingAndKeepsTheInterrupt_whenInterruptedDuringBackOff() {
        // given
        var sendFailure = new UncategorizedJmsException("connection closed by the broker");
        doAnswer(invocation -> {
            Thread.currentThread().interrupt();
            throw sendFailure;
        }).when(jmsTemplate).convertAndSend(DESTINATION, message, messagePostProcessor);
        var producer = createProducer(new FixedBackOff(1000, 2));

        // when
        ThrowingCallable send = () -> producer.sendMessage(message);

        // then
        assertThatThrownBy(send)
                .isSameAs(sendFailure)
                .satisfies(failure -> assertThat(failure.getSuppressed())
                        .singleElement()
                        .isInstanceOf(InterruptedException.class));
        verify(jmsTemplate, times(1)).convertAndSend(DESTINATION, message, messagePostProcessor);
        assertThat(Thread.interrupted()).isTrue();
    }

    @Test
    void backsOffOneThenTwoSecondsBeforeGivingUp_whenUsingTheDefaultRetry() {
        // given
        BackOffExecution execution = JmsMessageProducer.SEND_BACK_OFF.start();
        List<Long> backOffs = new ArrayList<>();

        // when
        for (long backOff = execution.nextBackOff(); backOff != BackOffExecution.STOP; backOff = execution
                .nextBackOff()) {
            backOffs.add(backOff);
        }

        // then
        assertThat(backOffs).containsExactly(1000L, 2000L);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private JmsMessageProducer createProducer(BackOff sendBackOff) {
        return new JmsMessageProducer(jmsTemplate, messagePostProcessor, messagingProperties, sendBackOff);
    }

    private List<String> logMessages(Level level) {
        return logAppender.list
                .stream()
                .filter(event -> event.getLevel() == level)
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
    }
}
