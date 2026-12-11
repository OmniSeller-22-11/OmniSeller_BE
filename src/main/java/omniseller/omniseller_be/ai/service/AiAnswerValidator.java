package omniseller.omniseller_be.ai.service;

import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.context.AiContext;

import java.util.List;

public interface AiAnswerValidator {

    List<String> validate(AiAnswer answer, AiContext context);
}
