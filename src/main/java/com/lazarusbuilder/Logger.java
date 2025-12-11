package com.lazarusbuilder;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Classe responsável por gerenciar logs em arquivo e console.
 */
public class Logger {
    private static Logger instance;
    private PrintWriter fileWriter;
    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final String logFileName;

    private Logger() {
        logFileName = "lazarus-builder-" + 
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".log";
        try {
            fileWriter = new PrintWriter(new FileWriter(logFileName, true));
        } catch (IOException e) {
            System.err.println("Erro ao criar arquivo de log: " + e.getMessage());
        }
    }

    public static Logger getInstance() {
        if (instance == null) {
            instance = new Logger();
        }
        return instance;
    }

    private String formatMessage(String level, String message) {
        return String.format("[%s] [%s] %s", 
            LocalDateTime.now().format(formatter), level, message);
    }

    public void info(String message) {
        String formatted = formatMessage("INFO", message);
        System.out.println(formatted);
        if (fileWriter != null) {
            fileWriter.println(formatted);
            fileWriter.flush();
        }
    }

    public void error(String message) {
        String formatted = formatMessage("ERROR", message);
        System.err.println(formatted);
        if (fileWriter != null) {
            fileWriter.println(formatted);
            fileWriter.flush();
        }
    }

    public void warn(String message) {
        String formatted = formatMessage("WARN", message);
        System.out.println(formatted);
        if (fileWriter != null) {
            fileWriter.println(formatted);
            fileWriter.flush();
        }
    }

    public void debug(String message) {
        String formatted = formatMessage("DEBUG", message);
        System.out.println(formatted);
        if (fileWriter != null) {
            fileWriter.println(formatted);
            fileWriter.flush();
        }
    }

    public void close() {
        if (fileWriter != null) {
            fileWriter.close();
        }
    }

    public String getLogFileName() {
        return logFileName;
    }
}
