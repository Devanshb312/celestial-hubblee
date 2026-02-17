package durable.engine;

import java.time.Instant;

public class StepResult {
    public String workflowId;
    public String stepKey;
    public String status; // "COMPLETED", "FAILED"
    public String output; // JSON serialized content
    public String isNull; // "true" or "false" to handle null returns
    public String timestamp;

    public StepResult() {}

    public StepResult(String workflowId, String stepKey, String status, String output) {
        this.workflowId = workflowId;
        this.stepKey = stepKey;
        this.status = status;
        this.output = output;
        this.timestamp = Instant.now().toString();
    }
}
