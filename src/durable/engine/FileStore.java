package durable.engine;

import java.io.*;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * simple file-based store that mimics a DB table.
 * format: line-delimited JSON-like objects.
 */
public class FileStore implements Store {
    private final String filePath;
    private final Map<String, StepResult> cache = new ConcurrentHashMap<>();

    public FileStore(String filePath) {
        this.filePath = filePath;
        load();
    }

    private synchronized void load() {
        File f = new File(filePath);
        if (!f.exists()) return;

        try (BufferedReader reader = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                StepResult res = parseLine(line);
                if (res != null) {
                    cache.put(res.workflowId + "::" + res.stepKey, res);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public StepResult getStep(String workflowId, String stepKey) {
        // In a real DB, we would query here. For file-based, we read from cache which is populated on load
        // and kept in sync. 
        // To be safe and "stateless", we could reload, but for performance we trust the cache + append-only log.
        // However, to strictly follow "check persistent storage", we rely on the fact that saveStep writes to disk.
        return cache.get(workflowId + "::" + stepKey);
    }

    @Override
    public synchronized void saveStep(StepResult result) {
        cache.put(result.workflowId + "::" + result.stepKey, result);
        try (FileWriter fw = new FileWriter(filePath, true);
             BufferedWriter bw = new BufferedWriter(fw);
             PrintWriter out = new PrintWriter(bw)) {
            out.println(serialize(result));
        } catch (IOException e) {
            throw new RuntimeException("Failed to save step to persistence", e);
        }
    }

    // Manual naive JSON serialization to avoid dependencies
    private String serialize(StepResult r) {
        // escaping quotes in output is critical
        String safeOutput = r.output == null ? "" : r.output.replace("\"", "\\\"").replace("\n", "\\n"); 
        return String.format(
            "{\"workflowId\":\"%s\", \"stepKey\":\"%s\", \"status\":\"%s\", \"output\":\"%s\", \"timestamp\":\"%s\"}",
            r.workflowId, r.stepKey, r.status, safeOutput, r.timestamp
        );
    }

    // Manual naive JSON parsing
    private StepResult parseLine(String line) {
        try {
            line = line.trim();
            if (!line.startsWith("{") || !line.endsWith("}")) return null;
            line = line.substring(1, line.length() - 1); // remove braces
            
            StepResult res = new StepResult();
            // This is a very hacky parser that relies on the specific order and format above.
            // A regex would be better but Java implementation of regex is enough.
            // Let's use simple string searching for keys.
            
            res.workflowId = extract(line, "workflowId");
            res.stepKey = extract(line, "stepKey");
            res.status = extract(line, "status");
            res.output = extract(line, "output");
            // unescape
            if (res.output != null) {
                res.output = res.output.replace("\\\"", "\"").replace("\\n", "\n");
            }
            res.timestamp = extract(line, "timestamp");
            
            return res;
        } catch (Exception e) {
            System.err.println("Failed to parse line: " + line);
            return null;
        }
    }

    private String extract(String line, String key) {
        String keyIdx = "\"" + key + "\":\"";
        int start = line.indexOf(keyIdx);
        if (start == -1) return null;
        start += keyIdx.length();
        
        // Find end quote, handling escaped quotes
        int end = start;
        while (true) {
            end = line.indexOf("\"", end);
            if (end == -1) return null; // Should not happen in valid JSON
            if (line.charAt(end - 1) != '\\') {
                break;
            }
            end++; // skip escaped quote
        }
        
        return line.substring(start, end);
    }
}
