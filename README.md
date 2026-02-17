# Native Durable Execution Engine (Java)

A lightweight, dependency-free Java library for durable execution, inspired by Temporal and Azure Durable Functions.

## Overview

This engine allows you to write standard Java code that can be interrupted (e.g., process crash) and resumed without re-executing completed side effects. It uses a file-based JSON store for persistence, ensuring it runs natively without external database dependencies (though the architecture supports swapping in a real RDBMS).

## Features

- **Step Primitive**: Wrap side effects in `ctx.step(...)` to make them durable.
- **Memoization**: Skips already completed steps on restart.
- **Concurrency**: Supports parallel execution using standard `CompletableFuture`.
- **Deterministic Sequencing**: Handles parallel step execution deterministically using per-ID sequence counters.
- **Dependency-Free**: Pure Java implementation (requires JDK 8+).

## Project Structure

- `src/durable/engine/`: Core library (Context, Store, Step logic).
- `src/durable/example/`: Example "Employee Onboarding" workflow.
- `Main.java`: CLI for running the workflow and simulating crashes.
- `run.bat`: Helper script to compile and run.

## Usage

### Prerequisites
- JDK 8 or higher (tested with JDK 23).
- Windows (batch script provided) or Linux/Mac (adapt `run.bat` to `run.sh`).

### Running the Workflow
```bash
.\run.bat
```

### Simulating a Crash
To demonstrate durability, you can force the engine to crash after a specific step:
```bash
# 1. Reset the storage and run until "ProvisionLaptop" completes, then crash.
.\run.bat --reset --crash-at ProvisionLaptop-1

# 2. Resume the workflow. It will skip "GenericStep" and "ProvisionLaptop", and continue.
.\run.bat
```

## Design Decisions

### 1. Persistence
To meet the "Native" requirement without complex dependency management (Maven/Gradle) for SQLite drivers, this implementation uses a **Robust File-Based JSON Store**. It mimics an RDBMS table structure (`workflow_id`, `step_key`, `status`, `output`) and flushes writes to disk immediately. This ensures durability even if the process is killed.

### 2. Sequence Management & Parallelism
The engine uses **Per-ID Logical Clocks** to handle loops and concurrency.
- **Problem**: Global sequence IDs are non-deterministic when steps run in parallel threads.
- **Solution**: The `DurableContext` maintains a counter for *each step ID* (e.g., "StepA" -> 1, "StepB" -> 1). This ensures that `StepA` in parallel with `StepB` always gets the key `StepA-1`, regardless of which one executes first.

### 3. Concurrency
Thread safety is ensured by:
- Using `ConcurrentHashMap` for defining sequences.
- Using `synchronized` blocks for file writes in `FileStore`.
- Supporting `CompletableFuture` for user-level concurrency.

## API Example
```java
public class MyWorkflow implements Workflow {
    @Override
    public void execute(DurableContext ctx) {
        // Sequential
        String result = ctx.step("Step1", String.class, () -> {
            return "Done";
        });

        // Parallel
        CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
            return ctx.step("Step2", String.class, () -> "Parallel");
        });
        
        future.join();
    }
}
```
