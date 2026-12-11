package omniseller.omniseller_be.shop.connector;

import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.SyncJobType;
import omniseller.omniseller_be.shop.enums.SyncSource;

public interface ChannelConnector {

    boolean supports(SyncSource source, Channel channel, SyncJobType jobType);

    SyncOutcome run(SyncJobContext context);
}
