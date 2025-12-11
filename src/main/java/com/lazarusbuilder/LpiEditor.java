package com.lazarusbuilder;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.ArrayList;

/**
 * Classe responsável por editar arquivos .lpi de forma XML-safe.
 */
public class LpiEditor {
    
    private final String lpiFilePath;
    private Document document;

    public LpiEditor(String lpiFilePath) {
        this.lpiFilePath = lpiFilePath;
    }

    /**
     * Carrega o arquivo .lpi.
     * 
     * @throws Exception Se houver erro ao carregar
     */
    public void load() throws Exception {
        File lpiFile = new File(lpiFilePath);
        if (!lpiFile.exists()) {
            throw new Exception("Arquivo .lpi não encontrado: " + lpiFilePath);
        }

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        document = builder.parse(lpiFile);
        document.getDocumentElement().normalize();
        
        Logger.getInstance().info("Arquivo .lpi carregado: " + lpiFilePath);
    }

    /**
     * Verifica se um diretório já está nos Search Paths (OtherUnitFiles).
     * 
     * @param directory Caminho do diretório
     * @return true se o diretório já está nos paths
     */
    public boolean directoryExistsInPaths(String directory) {
        if (directory == null || directory.trim().isEmpty()) {
            return false;
        }
        
        String normalizedDir = directory.replace("\\", "/").trim();
        
        try {
            // Procura por BuildModes
            NodeList buildModes = document.getElementsByTagName("BuildModes");
            if (buildModes.getLength() == 0) {
                return false;
            }

            for (int i = 0; i < buildModes.getLength(); i++) {
                Node buildModeNode = buildModes.item(i);
                if (buildModeNode.getNodeType() == Node.ELEMENT_NODE) {
                    Element buildModeElement = (Element) buildModeNode;
                    
                    NodeList compilerOptionsList = buildModeElement.getElementsByTagName("CompilerOptions");
                    for (int j = 0; j < compilerOptionsList.getLength(); j++) {
                        Element compilerOptions = (Element) compilerOptionsList.item(j);
                        
                        NodeList searchPathsList = compilerOptions.getElementsByTagName("SearchPaths");
                        if (searchPathsList.getLength() > 0) {
                            Element searchPaths = (Element) searchPathsList.item(0);
                            
                            NodeList otherUnitFilesList = searchPaths.getElementsByTagName("OtherUnitFiles");
                            if (otherUnitFilesList.getLength() > 0) {
                                Element otherUnitFiles = (Element) otherUnitFilesList.item(0);
                                String currentValue = otherUnitFiles.getAttribute("Value");
                                
                                if (currentValue != null && !currentValue.isEmpty()) {
                                    String[] paths = currentValue.split(";");
                                    for (String path : paths) {
                                        String normalizedPath = path.replace("\\", "/").trim();
                                        if (normalizedPath.equals(normalizedDir)) {
                                            return true;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            Logger.getInstance().warn("Erro ao verificar se diretório existe nos paths: " + e.getMessage());
        }
        
        return false;
    }

    /**
     * Adiciona o diretório de uma unit aos Unit Paths do projeto.
     * 
     * @param unitAbsolutePath Caminho absoluto da unit
     * @param repositoryRoot Raiz do repositório para calcular caminho relativo
     * @return true se o diretório foi adicionado com sucesso
     */
    public boolean addUnitDirectory(String unitAbsolutePath, String repositoryRoot) {
        try {
            // Obtém o diretório da unit
            Path unitPath = Paths.get(unitAbsolutePath);
            Path unitDir = unitPath.getParent();
            if (unitDir == null) {
                Logger.getInstance().error("Não foi possível obter diretório da unit: " + unitAbsolutePath);
                return false;
            }

            // Converte para relativo ao diretório do projeto (para os Unit Paths)
            Path projectDir = Paths.get(getProjectBaseDir()).toAbsolutePath().normalize();
            Path unitDirAbs = unitDir.toAbsolutePath().normalize();
            
            String relativeDirStr;
            if (unitDirAbs.startsWith(projectDir)) {
                // Se está dentro do diretório do projeto
                Path relativeDir = projectDir.relativize(unitDirAbs);
                relativeDirStr = relativeDir.toString().replace("\\", "/");
            } else {
                // Calcula relativo ao diretório do projeto
                Path relativeDir = projectDir.relativize(unitDirAbs);
                relativeDirStr = relativeDir.toString().replace("\\", "/");
            }

            Logger.getInstance().info("Adicionando diretório aos Unit Paths: " + relativeDirStr);
            
            boolean added = false;
            
            // 1. Adiciona ao CompilerOptions padrão (Default)
            if (addToCompilerOptions(relativeDirStr)) {
                Logger.getInstance().info("Diretório adicionado ao CompilerOptions Default");
                added = true;
            }

            // 2. Adiciona a todos os BuildModes
            NodeList buildModes = document.getElementsByTagName("Item");
            for (int i = 0; i < buildModes.getLength(); i++) {
                Node buildModeNode = buildModes.item(i);
                if (buildModeNode.getNodeType() == Node.ELEMENT_NODE) {
                    Element buildModeElement = (Element) buildModeNode;
                    
                    // Procura por CompilerOptions dentro deste BuildMode
                    NodeList compilerOptionsList = buildModeElement.getElementsByTagName("CompilerOptions");
                    for (int j = 0; j < compilerOptionsList.getLength(); j++) {
                        Element compilerOptions = (Element) compilerOptionsList.item(j);
                        if (addToSearchPaths(compilerOptions, relativeDirStr)) {
                            Logger.getInstance().info("Diretório adicionado ao BuildMode");
                            added = true;
                        }
                    }
                }
            }

            return added;
        } catch (Exception e) {
            Logger.getInstance().error("Erro ao adicionar diretório da unit: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Adiciona diretório ao CompilerOptions padrão (Default).
     */
    private boolean addToCompilerOptions(String relativeDirStr) {
        try {
            // Procura pelo CompilerOptions no nível root ou dentro de ProjectOptions
            NodeList compilerOptionsList = document.getElementsByTagName("CompilerOptions");
            
            for (int i = 0; i < compilerOptionsList.getLength(); i++) {
                Element compilerOptions = (Element) compilerOptionsList.item(i);
                
                // Verifica se não está dentro de um BuildMode (Item)
                Node parent = compilerOptions.getParentNode();
                if (parent != null && parent.getNodeName().equals("Item")) {
                    continue; // Pula BuildModes, vamos tratar separadamente
                }
                
                // Adiciona aos SearchPaths deste CompilerOptions
                if (addToSearchPaths(compilerOptions, relativeDirStr)) {
                    return true;
                }
            }
            
            return false;
        } catch (Exception e) {
            Logger.getInstance().warn("Erro ao adicionar ao CompilerOptions Default: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * Adiciona diretório ao SearchPaths de um CompilerOptions específico.
     */
    private boolean addToSearchPaths(Element compilerOptions, String relativeDirStr) {
        try {
            // Procura por SearchPaths
            NodeList searchPathsList = compilerOptions.getElementsByTagName("SearchPaths");
            Element searchPaths = null;
            
            if (searchPathsList.getLength() > 0) {
                searchPaths = (Element) searchPathsList.item(0);
            } else {
                // Cria SearchPaths se não existir
                searchPaths = document.createElement("SearchPaths");
                compilerOptions.appendChild(searchPaths);
            }
            
            // Procura por OtherUnitFiles
            NodeList otherUnitFilesList = searchPaths.getElementsByTagName("OtherUnitFiles");
            Element otherUnitFiles = null;
            
            if (otherUnitFilesList.getLength() > 0) {
                otherUnitFiles = (Element) otherUnitFilesList.item(0);
            } else {
                // Cria OtherUnitFiles se não existir
                otherUnitFiles = document.createElement("OtherUnitFiles");
                searchPaths.appendChild(otherUnitFiles);
            }
            
            String currentValue = otherUnitFiles.getAttribute("Value");
            
            // Verifica se o diretório já está na lista
            if (currentValue != null && !currentValue.isEmpty()) {
                String[] paths = currentValue.split(";");
                for (String path : paths) {
                    if (path.trim().equals(relativeDirStr)) {
                        // Já existe, não adiciona
                        return false;
                    }
                }
                
                // Adiciona o novo diretório
                String newValue = currentValue + ";" + relativeDirStr;
                otherUnitFiles.setAttribute("Value", newValue);
            } else {
                // Se não existe, cria
                otherUnitFiles.setAttribute("Value", relativeDirStr);
            }
            
            return true;
        } catch (Exception e) {
            Logger.getInstance().warn("Erro ao adicionar aos SearchPaths: " + e.getMessage());
            return false;
        }
    }

    /**
     * Salva as alterações no arquivo .lpi.
     * 
     * @throws Exception Se houver erro ao salvar
     */
    public void save() throws Exception {
        TransformerFactory transformerFactory = TransformerFactory.newInstance();
        Transformer transformer = transformerFactory.newTransformer();
        
        // Configurações para manter a formatação XML
        transformer.setOutputProperty(OutputKeys.INDENT, "yes");
        transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");

        DOMSource source = new DOMSource(document);
        StreamResult result = new StreamResult(new File(lpiFilePath));
        transformer.transform(source, result);
        
        Logger.getInstance().info("Arquivo .lpi salvo: " + lpiFilePath);
    }

    /**
     * Obtém o diretório base do projeto (diretório onde está o .lpi).
     * 
     * @return Caminho do diretório base
     */
    public String getProjectBaseDir() {
        Path lpiPath = Paths.get(lpiFilePath);
        return lpiPath.getParent().toString();
    }
}
