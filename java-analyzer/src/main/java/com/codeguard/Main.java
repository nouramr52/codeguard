package com.codeguard;

import com.codeguard.analyzer.AnalysisEngine;
import com.codeguard.model.AnalysisRequest;
import com.codeguard.model.AnalysisResult;
import com.codeguard.model.AnalysisSettings;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Command-line entry point of the CodeGuard analysis engine.
 *
 * Normal use (by the Node.js backend): a JSON request is written to standard input and the
 * JSON result is printed to standard output. Diagnostic messages go to standard error, so
 * standard output always contains only JSON.
 *
 * Manual use: java -jar codeguard-analyzer.jar path/to/File.java
 */
public class Main {

    /** Reads one analysis request, runs the analysis and prints the result as JSON. */
    public static void main(String[] args) {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        Gson gson = new GsonBuilder().disableHtmlEscaping().create();
        AnalysisResult result;
        int exitCode = 0;

        try {
            AnalysisRequest request = args.length > 0 ? requestFromFile(args[0]) : requestFromStdin(gson);
            result = new AnalysisEngine().analyze(request);
        } catch (JsonParseException e) {
            result = AnalysisResult.error("The analysis request is not valid JSON: " + e.getMessage());
            exitCode = 2;
        } catch (IOException e) {
            result = AnalysisResult.error("Could not read the input: " + e.getMessage());
            exitCode = 2;
        } catch (RuntimeException | StackOverflowError e) {
            // Unexpected analyzer failure: report it as JSON instead of crashing without output
            e.printStackTrace(System.err);
            result = AnalysisResult.error("Internal analyzer error: " + e);
            exitCode = 1;
        }

        out.println(gson.toJson(result));
        out.flush();
        System.exit(exitCode);
    }

    private static AnalysisRequest requestFromStdin(Gson gson) throws IOException {
        InputStream input = System.in;
        String json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        AnalysisRequest request = gson.fromJson(json, AnalysisRequest.class);
        if (request == null) {
            throw new JsonParseException("empty input");
        }
        return request;
    }

    private static AnalysisRequest requestFromFile(String path) throws IOException {
        Path file = Path.of(path);
        String source = Files.readString(file, StandardCharsets.UTF_8);
        return new AnalysisRequest(file.getFileName().toString(), source, new AnalysisSettings());
    }
}
