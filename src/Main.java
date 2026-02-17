import durable.engine.*;
import durable.example.OnboardingWorkflow;
import java.io.File;

public class Main {
    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--help")) {
            System.out.println("Usage: java Main [--crash-at <step-id>] [--reset]");
            return;
        }

        String crashAtStep = null;
        boolean reset = false;

        for (int i = 0; i < args.length; i++) {
            if ("--crash-at".equals(args[i]) && i + 1 < args.length) {
                crashAtStep = args[i + 1];
            }
            if ("--reset".equals(args[i])) {
                reset = true;
            }
        }

        String dbPath = "durable_storage.json";
        if (reset) {
            new File(dbPath).delete();
            System.out.println("Storage reset.");
        }

        // Initialize Store
        Store store = new FileStore(dbPath);

        // Crash Simulation Wrapper for Store
        if (crashAtStep != null) {
            final String targetStep = crashAtStep;
            final Store realStore = store;
            store = new Store() {
                @Override
                public StepResult getStep(String wf, String key) {
                    return realStore.getStep(wf, key);
                }

                @Override
                public void saveStep(StepResult res) {
                    // Check if the step key starts with the target (ignoring sequence suffix if user just gave base name)
                    // Or exact match
                    if (res.stepKey.startsWith(targetStep)) {
                        System.out.println("!!! CRASH SIMULATION CHECKPOINT !!!");
                        System.out.println("Crashing AFTER executing " + res.stepKey + " but BEFORE saving to DB (Zombie Step scenario)");
                        System.out.println("Actually, to simulate 'Crash', we should exit.");
                        System.out.println("If we exit BEFORE save, it's a Zombie step (work done, not remembered).");
                        System.out.println("If we exit AFTER save, it's a standard crash between steps.");
                        
                        // Let's simulate crash AFTER save for "Resilience" proof (skipping on next run),
                        // OR BEFORE save to prove it re-runs.
                        // The prompt asks to "simulate a crash at specific points".
                        // Let's assume standard "Crash after completion" if we want to show it skipping NEXT time.
                        // Or "Crash during execution" if we want to show re-run.
                        
                        // Let's do: Save, then Crash. This proves "Skip on Restart".
                        realStore.saveStep(res);
                        System.out.println("!!! PROCESS CRASHED !!!");
                        System.exit(1);
                    }
                    realStore.saveStep(res);
                }
            };
        }

        // Initialize Context
        DurableContext ctx = new DurableContext("onboarding-wf-001", store);

        // Run Workflow
        Workflow wf = new OnboardingWorkflow();
        try {
            wf.execute(ctx);
        } catch (Exception e) {
            System.err.println("Workflow Failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
