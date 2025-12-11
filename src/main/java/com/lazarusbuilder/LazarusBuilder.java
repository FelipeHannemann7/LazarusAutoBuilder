package com.lazarusbuilder;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Classe responsável por executar o build do projeto Lazarus e gerenciar o processo iterativo.
 */
public class LazarusBuilder {
    
    private final String lpiFilePath;
    private final String searchRoot;
    private final List<String> excludePaths;
    private final String lazbuildPath;
    private final ErrorParser errorParser;
    private final UnitFinder unitFinder;
    private final LpiEditor lpiEditor;
    private final AtomicBoolean paused;
    private final AtomicBoolean stopped;
    private BuildStatusListener statusListener;

    public interface BuildStatusListener {
        void onBuildStarted();
        void onBuildOutput(String line);
        void onUnitMissing(String unitName);
        void onUnitsFound(String unitName, List<String> foundPaths);
        /**
         * Chamado quando múltiplas units são encontradas. Deve retornar o índice da unit escolhida.
         * @param unitName Nome da unit
         * @param foundPaths Lista de caminhos encontrados
         * @return Índice da unit escolhida, ou -1 para cancelar
         */
        int onMultipleUnitsFound(String unitName, List<String> foundPaths);
        void onUnitAdded(String unitPath);
        void onBuildSuccess();
        void onBuildFailed(String reason);
        void onBuildError(String error);
    }

    public LazarusBuilder(String lpiFilePath, String searchRoot, List<String> excludePaths) {
        this(lpiFilePath, searchRoot, excludePaths, "lazbuild");
    }

    public LazarusBuilder(String lpiFilePath, String searchRoot, List<String> excludePaths, String lazbuildPath) {
        this.lpiFilePath = lpiFilePath;
        this.searchRoot = searchRoot;
        this.excludePaths = excludePaths;
        this.lazbuildPath = lazbuildPath != null ? lazbuildPath : "lazbuild";
        this.errorParser = new ErrorParser();
        this.unitFinder = new UnitFinder(searchRoot, excludePaths);
        this.lpiEditor = new LpiEditor(lpiFilePath);
        this.paused = new AtomicBoolean(false);
        this.stopped = new AtomicBoolean(false);
    }

    public void setStatusListener(BuildStatusListener listener) {
        this.statusListener = listener;
    }

    public void pause() {
        paused.set(true);
        Logger.getInstance().info("Build pausado");
    }

    public void resume() {
        paused.set(false);
        Logger.getInstance().info("Build retomado");
    }

    public void stop() {
        stopped.set(true);
        paused.set(false);
        Logger.getInstance().info("Build interrompido");
    }

    public boolean isPaused() {
        return paused.get();
    }

    public boolean isStopped() {
        return stopped.get();
    }

    /**
     * Executa o processo completo de build iterativo.
     */
    public void build() {
        try {
            lpiEditor.load();
            
            int iteration = 0;
            final int MAX_ITERATIONS = 100; // Limite de segurança
            String lastMissingUnit = null;
            int sameUnitCount = 0;
            
            while (!stopped.get() && iteration < MAX_ITERATIONS) {
                iteration++;
                Logger.getInstance().info("=== Iteração " + iteration + " ===");
                
                if (statusListener != null) {
                    statusListener.onBuildStarted();
                }

                // Aguarda se estiver pausado
                while (paused.get() && !stopped.get()) {
                    Thread.sleep(100);
                }
                
                if (stopped.get()) {
                    break;
                }

                // Executa o build
                BuildResult result = executeBuild();
                
                if (result.success) {
                    Logger.getInstance().info("Build concluído com sucesso!");
                    if (statusListener != null) {
                        statusListener.onBuildSuccess();
                    }
                    break;
                }

                // Extrai a unit faltante
                String missingUnit = errorParser.extractMissingUnit(result.output);
                
                if (missingUnit == null) {
                    Logger.getInstance().error("Não foi possível identificar unit faltante");
                    if (statusListener != null) {
                        statusListener.onBuildFailed("Não foi possível identificar unit faltante");
                    }
                    break;
                }

                // Detecta loop infinito (mesma unit repetida)
                if (missingUnit.equals(lastMissingUnit)) {
                    sameUnitCount++;
                    if (sameUnitCount >= 3) {
                        Logger.getInstance().error("Loop infinito detectado: unit '" + missingUnit + "' não pode ser resolvida após " + sameUnitCount + " tentativas");
                        if (statusListener != null) {
                            statusListener.onBuildFailed("Loop infinito: unit '" + missingUnit + "' não pode ser resolvida. Verifique se o diretório está nos Unit Paths.");
                        }
                        break;
                    }
                } else {
                    lastMissingUnit = missingUnit;
                    sameUnitCount = 1;
                }

                if (statusListener != null) {
                    statusListener.onUnitMissing(missingUnit);
                }

                // Busca a unit
                List<String> foundUnits = unitFinder.findUnit(missingUnit);
                
                if (foundUnits.isEmpty()) {
                    Logger.getInstance().error("Unit não encontrada: " + missingUnit);
                    if (statusListener != null) {
                        statusListener.onBuildFailed("Unit não encontrada: " + missingUnit);
                    }
                    break;
                }

                if (statusListener != null) {
                    statusListener.onUnitsFound(missingUnit, foundUnits);
                }

                // Se houver múltiplas units, o listener deve escolher qual usar
                String selectedUnit = foundUnits.get(0); // Default: primeira encontrada
                
                if (foundUnits.size() > 1 && statusListener != null) {
                    int choice = statusListener.onMultipleUnitsFound(missingUnit, foundUnits);
                    if (choice >= 0 && choice < foundUnits.size()) {
                        selectedUnit = foundUnits.get(choice);
                        Logger.getInstance().info("Unit selecionada pelo usuário: " + selectedUnit);
                    } else if (choice == -1) {
                        Logger.getInstance().warn("Seleção de unit cancelada pelo usuário");
                        if (statusListener != null) {
                            statusListener.onBuildFailed("Seleção de unit cancelada");
                        }
                        break;
                    } else {
                        Logger.getInstance().warn("Índice inválido, usando a primeira: " + selectedUnit);
                    }
                }

                // Adiciona apenas o diretório da unit aos Search Paths (OtherUnitFiles)
                boolean dirAdded = lpiEditor.addUnitDirectory(selectedUnit, searchRoot);
                
                if (dirAdded) {
                    lpiEditor.save();
                    Logger.getInstance().info("Diretório adicionado aos Search Paths (OtherUnitFiles)");
                    
                    if (statusListener != null) {
                        statusListener.onUnitAdded(selectedUnit);
                    }
                } else {
                    Logger.getInstance().warn("Diretório já estava nos Search Paths ou falha ao adicionar");
                }
            }

            if (iteration >= MAX_ITERATIONS) {
                Logger.getInstance().error("Limite de iterações atingido");
                if (statusListener != null) {
                    statusListener.onBuildFailed("Limite de iterações atingido");
                }
            }

        } catch (Exception e) {
            Logger.getInstance().error("Erro durante o build: " + e.getMessage());
            if (statusListener != null) {
                statusListener.onBuildError(e.getMessage());
            }
        }
    }

    /**
     * Executa o comando lazbuild e retorna o resultado.
     */
    private BuildResult executeBuild() throws Exception {
        // Verifica se o lazbuild existe
        java.io.File lazbuildFile = new java.io.File(lazbuildPath);
        if (!lazbuildFile.exists() && !lazbuildPath.equals("lazbuild")) {
            throw new Exception("lazbuild não encontrado em: " + lazbuildPath);
        }

        ProcessBuilder processBuilder = new ProcessBuilder(lazbuildPath, lpiFilePath);
        processBuilder.redirectErrorStream(true);
        
        Process process;
        try {
            process = processBuilder.start();
        } catch (java.io.IOException e) {
            if (e.getMessage().contains("error=2") || e.getMessage().contains("No such file")) {
                throw new Exception("lazbuild não encontrado. Verifique se o caminho está correto: " + lazbuildPath, e);
            }
            throw e;
        }
        
        StringBuilder output = new StringBuilder();
        StringBuilder errorOutput = new StringBuilder();
        
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()))) {
            
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
                
                // Filtra mensagens para mostrar apenas as importantes
                if (shouldLogLine(line)) {
                    Logger.getInstance().info(line);
                    
                    if (statusListener != null) {
                        statusListener.onBuildOutput(line);
                    }
                }
            }
        }

        int exitCode = process.waitFor();
        String outputString = output.toString();
        
        boolean success = exitCode == 0 && errorParser.isBuildSuccessful(outputString);
        
        return new BuildResult(success, outputString, exitCode);
    }

    /**
     * Filtra linhas de log para mostrar apenas as importantes.
     * Remove Notes, Hints e alguns Warnings para reduzir ruído.
     */
    private boolean shouldLogLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return false;
        }
        
        String lowerLine = line.toLowerCase();
        
        // Não mostra Notes e Hints
        if (lowerLine.contains("note:") || lowerLine.contains("hint:")) {
            return false;
        }
        
        // Não mostra Warnings sobre deprecation e inline
        if (lowerLine.contains("warning:") && 
            (lowerLine.contains("deprecated") || 
             lowerLine.contains("is not inlined") ||
             lowerLine.contains("never used"))) {
            return false;
        }
        
        // Mostra apenas linhas importantes:
        // - Fatal, Error
        // - Compiling (para saber o progresso)
        // - using config file
        // - Free Pascal Compiler
        // - Target OS
        return lowerLine.contains("fatal:") ||
               lowerLine.contains("error:") ||
               lowerLine.contains("compiling") ||
               lowerLine.contains("using config") ||
               lowerLine.contains("free pascal compiler") ||
               lowerLine.contains("target os") ||
               lowerLine.contains("copyright");
    }

    private static class BuildResult {
        final boolean success;
        final String output;
        final int exitCode;

        BuildResult(boolean success, String output, int exitCode) {
            this.success = success;
            this.output = output;
            this.exitCode = exitCode;
        }
    }
}
