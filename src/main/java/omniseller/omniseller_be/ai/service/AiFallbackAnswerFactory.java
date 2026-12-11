package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.context.AiContext;

public interface AiFallbackAnswerFactory {

    AiAnswer build(AiContext context);
}
