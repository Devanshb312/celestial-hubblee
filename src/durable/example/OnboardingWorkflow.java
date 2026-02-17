package durable.example;

import durable.engine.DurableContext;
import durable.engine.Workflow;
import java.util.concurrent.CompletableFuture;

public class OnboardingWorkflow implements Workflow {
    @Override
    public void execute(DurableContext ctx) {
        System.out.println("Starting Onboarding Workflow...");

        // Step 1: Create Record (Sequential)
        String employeeId = ctx.step("GenericStep", String.class, () -> {
            System.out.println("-> Creating Employee Record in HR System...");
            Thread.sleep(1000); // Simulate work
            return "EMP-12345";
        });
        System.out.println("Step 1 Completed. Employee ID: " + employeeId);

        // Step 2 & 3: Provision Laptop & Access (Parallel)
        // Note: We use ctx.step inside the futures.
        // Critical: The "id" for parallel steps must be distinct.

        CompletableFuture<String> laptopFuture = CompletableFuture.supplyAsync(() -> {
            return ctx.step("ProvisionLaptop", String.class, () -> {
                System.out.println("-> Provisioning Laptop...");
                Thread.sleep(2000); // Simulate longer work
                return "MacBookPro-X1";
            });
        });

        CompletableFuture<String> accessFuture = CompletableFuture.supplyAsync(() -> {
            return ctx.step("ProvisionAccess", String.class, () -> {
                System.out.println("-> Granting AWS Access...");
                Thread.sleep(1500); 
                return "AWS-Admin-Role";
            });
        });

        // Wait for both
        CompletableFuture.allOf(laptopFuture, accessFuture).join();
        
        String laptop = laptopFuture.join();
        String access = accessFuture.join();
        System.out.println("Step 2 & 3 Completed. Laptop: " + laptop + ", Access: " + access);

        // Step 4: Send Welcome Email (Sequential)
        ctx.step("SendEmail", String.class, () -> {
            System.out.println("-> Sending Welcome Email to " + employeeId + "...");
            Thread.sleep(500);
            return "Sent";
        });
        System.out.println("Step 4 Completed. Workflow Finished.");
    }
}
