package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;

import java.util.UUID;

public interface AiContextAssembler {

    AiContext assemble(UUID workspaceId, AiInteractionRequest request);
}
