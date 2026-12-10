package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.gateway.AiStreamListener;
import omniseller.omniseller_be.ai.dto.request.AiInteractionRequest;
import omniseller.omniseller_be.ai.dto.request.AiUserActionRequest;
import omniseller.omniseller_be.ai.dto.response.AiInteractionResponse;
import omniseller.omniseller_be.common.dto.PageResponse;

import java.util.Optional;
import java.util.UUID;

public interface AiInteractionService {

    AiInteractionResponse askAi(UUID workspaceId, UUID membershipId, AiInteractionRequest request);

    AiInteractionResponse askAi(UUID workspaceId, UUID membershipId, AiInteractionRequest request,
                                AiStreamListener listener);

    Optional<AiInteractionResponse> askCached(UUID workspaceId, UUID membershipId, AiInteractionRequest request);

    PageResponse<AiInteractionResponse> getHistory(UUID membershipId, String search, int page, int size);

    AiInteractionResponse getById(UUID id);

    AiInteractionResponse updateUserAction(UUID id, AiUserActionRequest request);
}
