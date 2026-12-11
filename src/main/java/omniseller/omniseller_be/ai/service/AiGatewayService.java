package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;
import omniseller.omniseller_be.ai.dto.gateway.AiStreamListener;

import java.util.Optional;

public interface AiGatewayService {

    Optional<AiGatewayResult> lookupCached(AiContext context);

    AiGatewayResult answer(AiContext context, AiStreamListener listener);
}
