package com.lazarusbuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Classe responsável por extrair informações de units faltantes dos erros do lazbuild.
 */
public class ErrorParser {
    
    // Padrões para diferentes formatos de erro do Lazarus/Free Pascal
    // Ordem importa: padrões mais específicos primeiro
    // IMPORTANTE: [\w.]+ captura nomes com pontos (ex: ACBrNFe.Classes, System.SysUtils)
    private static final Pattern[] ERROR_PATTERNS = {
        // Padrão: Illegal unit name: ACBrNFSe (expecting ACBRNFSEDANFSECLASS)
        // Captura o nome esperado dentro dos parênteses
        Pattern.compile("Illegal unit name:.*\\(expecting ([A-Z0-9_.]+)\\)", Pattern.CASE_INSENSITIVE),
        
        // Padrão: Unit StrUtilsEx searched but StrUtils found
        Pattern.compile("Unit ([\\w.]+) searched but ([\\w.]+) found", Pattern.CASE_INSENSITIVE),
        
        // Padrão Free Pascal: Can't find unit ACBrNFe.Classes used by
        Pattern.compile("Can't find unit ([\\w.]+) used by", Pattern.CASE_INSENSITIVE),
        
        // Padrão: Cannot find unit ACBrNFe.Classes used by
        Pattern.compile("Cannot find unit ([\\w.]+) used by", Pattern.CASE_INSENSITIVE),
        
        // Padrão: Cannot find ACBrNFe.Classes used by
        Pattern.compile("Cannot find ([\\w.]+) used by"),
        
        // Padrão Free Pascal: Can't find unit ACBrNFe.Classes
        Pattern.compile("Can't find unit ([\\w.]+)", Pattern.CASE_INSENSITIVE),
        
        // Padrão: Cannot find unit ACBrNFe.Classes
        Pattern.compile("Cannot find unit ([\\w.]+)"),
        
        // Padrão alternativo: Unit not found: ACBrNFe.Classes
        Pattern.compile("Unit not found: ([\\w.]+)"),
        
        // Padrão: Error: Unit 'ACBrNFe.Classes' not found
        Pattern.compile("Unit ['\"]?([\\w.]+)['\"]? not found", Pattern.CASE_INSENSITIVE),
        
        // Padrão: ACBrNFe.Classes not found
        Pattern.compile("([\\w.]+) not found")
    };

    /**
     * Extrai o nome da unit faltante de uma mensagem de erro.
     * 
     * @param errorMessage A mensagem de erro completa do lazbuild
     * @return O nome da unit faltante, ou null se não for encontrado
     */
    public String extractMissingUnit(String errorMessage) {
        if (errorMessage == null || errorMessage.trim().isEmpty()) {
            return null;
        }

        // Primeiro, tenta encontrar em linhas individuais (mais preciso)
        String[] lines = errorMessage.split("\n");
        for (String line : lines) {
            // Procura por linhas que contêm erros de unit
            String lowerLine = line.toLowerCase();
            if (lowerLine.contains("find unit") || 
                lowerLine.contains("can't find") || 
                lowerLine.contains("cannot find") ||
                lowerLine.contains("illegal unit name")) {
                
                Logger.getInstance().debug("Analisando linha de erro: " + line);
                for (Pattern pattern : ERROR_PATTERNS) {
                    Matcher matcher = pattern.matcher(line);
                    if (matcher.find()) {
                        String unitName = matcher.group(1).trim();
                        // Valida que não é uma palavra comum que pode ser capturada incorretamente
                        if (isValidUnitName(unitName)) {
                            Logger.getInstance().info("Unit faltante detectada na linha: " + line.trim());
                            Logger.getInstance().info("Unit faltante extraída: " + unitName);
                            return unitName;
                        } else {
                            Logger.getInstance().debug("Nome extraído não é válido (ignorado): " + unitName);
                        }
                    }
                }
            }
        }

        // Se não encontrou em linhas específicas, tenta em toda a mensagem
        for (Pattern pattern : ERROR_PATTERNS) {
            Matcher matcher = pattern.matcher(errorMessage);
            if (matcher.find()) {
                String unitName = matcher.group(1).trim();
                if (isValidUnitName(unitName)) {
                    Logger.getInstance().debug("Unit faltante detectada: " + unitName);
                    return unitName;
                }
            }
        }

        Logger.getInstance().warn("Não foi possível extrair unit faltante do erro");
        Logger.getInstance().debug("Mensagem de erro completa: " + errorMessage);
        return null;
    }

    /**
     * Valida se o nome extraído parece ser um nome válido de unit.
     * Filtra palavras comuns que podem ser capturadas incorretamente.
     */
    private boolean isValidUnitName(String name) {
        if (name == null || name.length() < 2) {
            return false;
        }
        
        // Palavras comuns que não são nomes de units
        String[] invalidNames = {
            "file", "find", "unit", "used", "by", "can", "t", "cannot",
            "error", "fatal", "not", "found", "compiling", "compilation"
        };
        
        String lowerName = name.toLowerCase();
        for (String invalid : invalidNames) {
            if (lowerName.equals(invalid)) {
                return false;
            }
        }
        
        // Nome de unit pode conter:
        // - Letras (a-z, A-Z)
        // - Números (0-9)
        // - Underscore (_)
        // - Pontos (.) para namespaces (ex: ACBrNFe.Classes, System.SysUtils)
        // Deve começar com letra e não pode terminar com ponto
        return name.matches("^[a-zA-Z][a-zA-Z0-9_.]*[a-zA-Z0-9_]$") || 
               name.matches("^[a-zA-Z][a-zA-Z0-9_]*$");
    }

    /**
     * Verifica se a mensagem indica que o build foi bem-sucedido.
     * 
     * @param output A saída completa do lazbuild
     * @return true se o build foi bem-sucedido
     */
    public boolean isBuildSuccessful(String output) {
        if (output == null) {
            return false;
        }
        
        String lowerOutput = output.toLowerCase();
        
        // Se não há erros ou fatais, e há indicação de sucesso
        boolean hasErrors = lowerOutput.contains("error") || 
                           lowerOutput.contains("fatal") ||
                           lowerOutput.contains("cannot find");
        
        boolean hasSuccess = lowerOutput.contains("success") || 
                            lowerOutput.contains("compiled successfully") ||
                            lowerOutput.contains("compilation finished");
        
        // Se não há erros e há sucesso, ou se não há erros e o build terminou normalmente
        return !hasErrors && (hasSuccess || (!lowerOutput.contains("compiling") && output.trim().length() > 0));
    }

    /**
     * Verifica se há erros na saída do build.
     * 
     * @param output A saída completa do lazbuild
     * @return true se há erros
     */
    public boolean hasErrors(String output) {
        if (output == null) {
            return false;
        }
        
        String lowerOutput = output.toLowerCase();
        return lowerOutput.contains("error") || 
               lowerOutput.contains("fatal") ||
               lowerOutput.contains("cannot find");
    }

    /**
     * Extrai todas as units faltantes de uma saída completa do build.
     * 
     * @param output A saída completa do lazbuild
     * @return Lista de units faltantes encontradas
     */
    public List<String> extractAllMissingUnits(String output) {
        List<String> missingUnits = new ArrayList<>();
        
        if (output == null || output.trim().isEmpty()) {
            return missingUnits;
        }

        // Divide a saída em linhas e processa cada uma
        String[] lines = output.split("\n");
        for (String line : lines) {
            String unit = extractMissingUnit(line);
            if (unit != null && !missingUnits.contains(unit)) {
                missingUnits.add(unit);
            }
        }

        return missingUnits;
    }
}
