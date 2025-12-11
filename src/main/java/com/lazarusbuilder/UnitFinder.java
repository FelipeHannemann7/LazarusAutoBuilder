package com.lazarusbuilder;

import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Classe responsável por buscar arquivos .pas no sistema de arquivos.
 */
public class UnitFinder {
    
    private final String searchRoot;
    private final List<String> excludePaths;

    public UnitFinder(String searchRoot, List<String> excludePaths) {
        this.searchRoot = searchRoot;
        this.excludePaths = excludePaths != null ? excludePaths : new ArrayList<>();
    }

    /**
     * Busca um arquivo .pas correspondente ao nome da unit.
     * 
     * @param unitName Nome da unit (sem extensão)
     * @return Lista de caminhos encontrados (pode estar vazia ou conter múltiplos)
     */
    public List<String> findUnit(String unitName) {
        List<String> foundFiles = new ArrayList<>();
        
        if (unitName == null || unitName.trim().isEmpty()) {
            return foundFiles;
        }

        String fileName = unitName.trim() + ".pas";
        Logger.getInstance().info("Buscando unit: " + fileName + " em " + searchRoot);

        try {
            Path rootPath = Paths.get(searchRoot);
            if (!Files.exists(rootPath) || !Files.isDirectory(rootPath)) {
                Logger.getInstance().error("Diretório de busca não existe: " + searchRoot);
                return foundFiles;
            }

            try (Stream<Path> paths = Files.walk(rootPath)) {
                paths.filter(Files::isRegularFile)
                     .filter(path -> path.getFileName().toString().equalsIgnoreCase(fileName))
                     .filter(path -> !isExcluded(path))
                     .forEach(path -> {
                         String absolutePath = path.toAbsolutePath().toString();
                         foundFiles.add(absolutePath);
                         Logger.getInstance().debug("Unit encontrada: " + absolutePath);
                     });
            }
        } catch (IOException e) {
            Logger.getInstance().error("Erro ao buscar unit: " + e.getMessage());
        }

        Logger.getInstance().info("Total de units encontradas para " + unitName + ": " + foundFiles.size());
        return foundFiles;
    }

    /**
     * Verifica se um caminho está na lista de exclusões.
     * 
     * @param path O caminho a verificar
     * @return true se o caminho deve ser excluído
     */
    private boolean isExcluded(Path path) {
        Path pathAbs = path.toAbsolutePath().normalize();
        
        for (String excludePath : excludePaths) {
            Path exclude = Paths.get(excludePath).toAbsolutePath().normalize();
            
            // Verifica se o caminho COMEÇA COM o caminho de exclusão (não apenas contém)
            if (pathAbs.startsWith(exclude)) {
                Logger.getInstance().debug("Caminho excluído: " + pathAbs);
                return true;
            }
        }
        
        return false;
    }

    /**
     * Converte um caminho absoluto para relativo à raiz do repositório.
     * 
     * @param absolutePath Caminho absoluto
     * @param repositoryRoot Raiz do repositório (ex: /media/felipe/Auxiliar/oniun/repositorios/oniun-dfe)
     * @return Caminho relativo à raiz
     */
    public String toRelativePath(String absolutePath, String repositoryRoot) {
        try {
            Path absolute = Paths.get(absolutePath).toAbsolutePath().normalize();
            Path root = Paths.get(repositoryRoot).toAbsolutePath().normalize();
            
            Logger.getInstance().debug("Convertendo caminho: " + absolutePath + " relativo à raiz: " + repositoryRoot);
            
            // Se o arquivo está dentro da raiz do repositório
            if (absolute.startsWith(root)) {
                Path relative = root.relativize(absolute);
                String result = relative.toString().replace("\\", "/");
                Logger.getInstance().debug("Caminho relativo à raiz: " + result);
                return result;
            }
            
            Logger.getInstance().warn("Arquivo não está dentro da raiz do repositório. Usando caminho absoluto.");
            return absolutePath;
        } catch (Exception e) {
            Logger.getInstance().warn("Erro ao converter para caminho relativo: " + e.getMessage());
            e.printStackTrace();
            return absolutePath;
        }
    }

    /**
     * Converte um caminho absoluto para relativo ao diretório do projeto (.lpi),
     * mas usando a raiz do repositório como referência para o cálculo.
     * 
     * @param absolutePath Caminho absoluto
     * @param projectBaseDir Diretório onde está o arquivo .lpi
     * @param repositoryRoot Raiz do repositório
     * @return Caminho relativo ao diretório do .lpi
     */
    public String toRelativePathFromProject(String absolutePath, String projectBaseDir, String repositoryRoot) {
        try {
            Path absolute = Paths.get(absolutePath).toAbsolutePath().normalize();
            Path projectDir = Paths.get(projectBaseDir).toAbsolutePath().normalize();
            Path repoRoot = Paths.get(repositoryRoot).toAbsolutePath().normalize();
            
            Logger.getInstance().debug("Convertendo caminho para relativo ao projeto: " + absolutePath);
            Logger.getInstance().debug("Diretório do projeto: " + projectBaseDir);
            Logger.getInstance().debug("Raiz do repositório: " + repositoryRoot);
            
            // Se o arquivo está dentro do diretório do projeto
            if (absolute.startsWith(projectDir)) {
                Path relative = projectDir.relativize(absolute);
                String result = relative.toString().replace("\\", "/");
                Logger.getInstance().debug("Caminho relativo ao projeto: " + result);
                return result;
            }
            
            // Se ambos estão dentro da raiz do repositório, calcula relativo ao projeto
            if (absolute.startsWith(repoRoot) && projectDir.startsWith(repoRoot)) {
                // Calcula o caminho relativo do projeto até o arquivo
                Path relative = projectDir.relativize(absolute);
                String result = relative.toString().replace("\\", "/");
                Logger.getInstance().debug("Caminho relativo calculado (ambos na raiz): " + result);
                return result;
            }
            
            Logger.getInstance().warn("Não foi possível calcular caminho relativo ao projeto, usando absoluto");
            return absolutePath;
        } catch (Exception e) {
            Logger.getInstance().warn("Erro ao converter para caminho relativo ao projeto: " + e.getMessage());
            e.printStackTrace();
            return absolutePath;
        }
    }
    
    /**
     * Encontra o diretório comum mais profundo entre dois caminhos.
     */
    private Path findCommonBase(Path path1, Path path2) {
        // Começa do diretório pai do path1 e vai subindo
        Path current = path1.getParent();
        while (current != null) {
            if (path2.startsWith(current)) {
                return current;
            }
            current = current.getParent();
        }
        return null;
    }
    
    /**
     * Conta quantos níveis precisa subir de 'from' até 'to'.
     */
    private int countLevelsUp(Path from, Path to) {
        int count = 0;
        Path current = from;
        while (current != null && !current.equals(to)) {
            current = current.getParent();
            if (current != null) {
                count++;
            }
        }
        return count;
    }
}
