package durable.engine;

public interface Workflow {
    void execute(DurableContext ctx);
}
