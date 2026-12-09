package omniseller.omniseller_be.ai.dto.gateway;

@FunctionalInterface
public interface AiStreamListener {

    void onHeadline(String delta);
}
