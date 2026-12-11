package omniseller.omniseller_be.workspace;

import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.common.mail.MailMessage;
import omniseller.omniseller_be.common.service.MailService;
import omniseller.omniseller_be.workspace.config.WorkspaceConfig;
import omniseller.omniseller_be.workspace.service.implement.InvitationMailerImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

class InvitationMailerImplTest {

    @Test
    void fillsTheTemplateAndEscapesNamesInHtml() {
        MailService mail = mock(MailService.class);
        when(mail.send(any())).thenReturn(true);
        InvitationMailerImpl mailer = new InvitationMailerImpl(mail, WorkspaceConfig.loadInviteEmail(new ObjectMapper()));

        boolean sent = mailer.send("lan@example.com", "Phát <Owner>", "Shop & Co", "staff",
            "https://app.2211.vn/invite/abc", Instant.parse("2026-12-17T03:00:00Z"), "invite-1");

        ArgumentCaptor<MailMessage> message = ArgumentCaptor.forClass(MailMessage.class);
        verify(mail).send(message.capture());
        assertThat(sent).isTrue();
        assertThat(message.getValue().subject()).isEqualTo("Phát <Owner> mời bạn vào Shop & Co trên 22.11 Creative");
        assertThat(message.getValue().html()).contains("Phát &lt;Owner&gt;").contains("Shop &amp; Co")
            .contains("Nhân viên").contains("https://app.2211.vn/invite/abc").contains("10:00 17/12/2026")
            .doesNotContain("{{");
        assertThat(message.getValue().text()).contains("https://app.2211.vn/invite/abc").doesNotContain("{{");
        assertThat(message.getValue().idempotencyKey()).isEqualTo("invite-1");
    }
}
