package omniseller.omniseller_be.common.exception;

public class FeatureLockedException extends RuntimeException {

    private final String feature;
    private final String requiredPlan;

    public FeatureLockedException(String feature, String requiredPlan, String message) {
        super(message);
        this.feature = feature;
        this.requiredPlan = requiredPlan;
    }

    public String getFeature() {
        return feature;
    }

    public String getRequiredPlan() {
        return requiredPlan;
    }
}
