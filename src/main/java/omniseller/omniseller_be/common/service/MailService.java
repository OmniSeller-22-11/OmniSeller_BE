package omniseller.omniseller_be.common.service;

import omniseller.omniseller_be.common.mail.MailMessage;

public interface MailService {

    boolean configured();

    boolean send(MailMessage message);
}
