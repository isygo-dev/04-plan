package eu.isygoit.service.impl;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.dto.data.MailMessageDto;
import eu.isygoit.enums.IEnumEmailTemplate;
import eu.isygoit.service.IMsgService;
import eu.isygoit.types.MsgTemplateVariables;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class SchedulePublicationEmailNotifier {

    private final IMsgService msgService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSchedulePublished(SchedulePublicationEmailRequestedEvent event) {
        for (int index = 0; index < event.recipients().size(); index++) {
            SchedulePublicationEmailRequestedEvent.Recipient recipient = event.recipients().get(index);
            try {
                MailMessageDto message = MailMessageDto.builder()
                        .senderTenant(event.tenant())
                        .templateName(IEnumEmailTemplate.Types.WORKFORCE_PUBLISHED_TEMPLATE)
                        .fromAddr("noreply@" + TenantConstants.DEFAULT_TENANT_NAME.toLowerCase() + ".com")
                        .toAddr(recipient.email())
                        .subject("Published work schedule: " + event.scheduleCode())
                        .variables(MailMessageDto.getVariablesAsString(Map.of(
                                "V_EMPLOYEE_NAME", recipient.name(),
                                "V_SCHEDULE_CODE", event.scheduleCode(),
                                "V_START_DATE", event.startDate().toString(),
                                "V_END_DATE", event.endDate().toString(),
                                "V_PUBLICATION_VERSION", Integer.toString(event.publicationVersion()),
                                "V_CHANGED_ASSIGNMENT_COUNT", Integer.toString(event.changedAssignmentCount())
                        )))
                        .build();
                msgService.sendMessage(event.tenant(), message, true);
            } catch (Exception exception) {
                log.error("Failed to queue schedule publication email for schedule {} (recipient {} of {})",
                        event.scheduleCode(), index + 1, event.recipients().size(), exception);
            }
        }
    }
}
