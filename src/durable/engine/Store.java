package durable.engine;

public interface Store {
    StepResult getStep(String workflowId, String stepKey);
    void saveStep(StepResult result);
}
