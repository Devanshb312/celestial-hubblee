package durable.engine;

import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ConcurrentHashMap;

public class DurableContext {
    private final String workflowId;
    private final Store store;
    
    // Per-ID Logical clock (Name -> Count) to ensure deterministic keys even in parallel
    private final ConcurrentHashMap<String, AtomicInteger> outputSequences = new ConcurrentHashMap<>();

    public DurableContext(String workflowId, Store store) {
        this.workflowId = workflowId;
        this.store = store;
    }

    /**
     * The core Step primitive.
     * @param id The developer-assigned ID for the step.
     * @param returnType The class of the return type for deserialization.
     * @param fn The function to execute.
     * @return The result of type T.
     */
    public <T> T step(String id, Class<T> returnType, Callable<T> fn) {
        // 1. Sequence Management (Per ID)
        AtomicInteger counter = outputSequences.computeIfAbsent(id, k -> new AtomicInteger(0));
        int seq = counter.incrementAndGet();
        String stepKey = id + "-" + seq;

        // 2. Check Persistence (Memoization)
        StepResult existing = store.getStep(workflowId, stepKey);
        
        if (existing != null && "COMPLETED".equals(existing.status)) {
            System.out.println("[ENGINE] Skipping completed step: " + stepKey);
            return deserialize(existing.output, returnType);
        }

        // 3. Execution
        System.out.println("[ENGINE] Executing step: " + stepKey);
        T result;
        try {
            result = fn.call();
        } catch (Exception e) {
            throw new RuntimeException("Step failed: " + stepKey, e);
        }

        // 4. Persistence (Commit)
        StepResult newRecord = new StepResult();
        newRecord.workflowId = workflowId;
        newRecord.stepKey = stepKey;
        newRecord.status = "COMPLETED";
        newRecord.output = serialize(result);
        
        store.saveStep(newRecord);
        return result;
    }

    private <T> String serialize(T obj) {
        if (obj == null) return "null";
        return obj.toString();
    }

    @SuppressWarnings("unchecked")
    private <T> T deserialize(String str, Class<T> clazz) {
        if ("null".equals(str)) return null;
        if (clazz == String.class) return (T) str;
        if (clazz == Integer.class) return (T) Integer.valueOf(str);
        if (clazz == Boolean.class) return (T) Boolean.valueOf(str);
        if (clazz == Void.class) return null;
        
        throw new IllegalArgumentException("Unsupported type for serialization in native mode: " + clazz.getName());
    }
}
