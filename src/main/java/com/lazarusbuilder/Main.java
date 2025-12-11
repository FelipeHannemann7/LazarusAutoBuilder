package com.lazarusbuilder;

import javax.swing.*;
import javax.swing.text.DefaultCaret;
import java.awt.*;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Classe principal com interface gráfica Swing.
 */
public class Main extends JFrame {
    
    private JTextField lpiPathField;
    private JTextField searchRootField;
    private JTextField excludePathField;
    private JTextField lazbuildPathField;
    private JTextArea logArea;
    private JButton startButton;
    private JButton pauseButton;
    private JButton stopButton;
    private JButton restartButton;
    private JLabel statusLabel;
    private JProgressBar progressBar;
    
    private LazarusBuilder builder;
    private ExecutorService executor;
    private boolean isRunning;

    public Main() {
        initializeGUI();
    }

    private void initializeGUI() {
        setTitle("Lazarus Auto Builder");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 700);
        setLocationRelativeTo(null);

        // Painel principal
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Painel de configuração
        JPanel configPanel = createConfigPanel();
        mainPanel.add(configPanel, BorderLayout.NORTH);

        // Área de log
        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        logArea.setBackground(Color.BLACK);
        logArea.setForeground(Color.GREEN);
        
        DefaultCaret caret = (DefaultCaret) logArea.getCaret();
        caret.setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);
        
        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Logs"));
        mainPanel.add(scrollPane, BorderLayout.CENTER);

        // Painel de controles
        JPanel controlPanel = createControlPanel();
        mainPanel.add(controlPanel, BorderLayout.SOUTH);

        add(mainPanel);
    }

    private JPanel createConfigPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Configurações"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        // Caminho do .lpi
        gbc.gridx = 0; gbc.gridy = 0;
        panel.add(new JLabel("Arquivo .lpi:"), gbc);
        gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
        lpiPathField = new JTextField("/media/felipe/Auxiliar/oniun/repositorios/oniun-dfe/project/cteenvio/cteenvio.lpi", 40);
        panel.add(lpiPathField, gbc);
        gbc.gridx = 2;
        JButton browseLpiButton = new JButton("Procurar...");
        browseLpiButton.addActionListener(e -> browseFile(lpiPathField, "Arquivo .lpi", "lpi"));
        panel.add(browseLpiButton, gbc);

        // Diretório de busca
        gbc.gridx = 0; gbc.gridy = 1; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0;
        panel.add(new JLabel("Diretório de busca:"), gbc);
        gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
        searchRootField = new JTextField("/media/felipe/Auxiliar/oniun/repositorios/oniun-dfe", 40);
        panel.add(searchRootField, gbc);
        gbc.gridx = 2;
        JButton browseSearchButton = new JButton("Procurar...");
        browseSearchButton.addActionListener(e -> browseDirectory(searchRootField));
        panel.add(browseSearchButton, gbc);

        // Diretório de exclusão
        gbc.gridx = 0; gbc.gridy = 2; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0;
        panel.add(new JLabel("Excluir diretório:"), gbc);
        gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
        excludePathField = new JTextField("/media/felipe/Auxiliar/oniun/repositorios/oniun-dfe/vendor/acbr", 40);
        panel.add(excludePathField, gbc);
        gbc.gridx = 2;
        JButton browseExcludeButton = new JButton("Procurar...");
        browseExcludeButton.addActionListener(e -> browseDirectory(excludePathField));
        panel.add(browseExcludeButton, gbc);

        // Caminho do lazbuild
        gbc.gridx = 0; gbc.gridy = 3; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0;
        panel.add(new JLabel("Caminho lazbuild:"), gbc);
        gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
        String defaultLazbuild = findLazbuild();
        // Usa o caminho padrão do usuário se não encontrar automaticamente
        String lazbuildDefault = defaultLazbuild != null ? defaultLazbuild : "/media/felipe/Auxiliar/fpcupdeluxe/lazarus/lazbuild";
        lazbuildPathField = new JTextField(lazbuildDefault, 40);
        panel.add(lazbuildPathField, gbc);
        gbc.gridx = 2;
        JButton browseLazbuildButton = new JButton("Procurar...");
        browseLazbuildButton.addActionListener(e -> browseFile(lazbuildPathField, "Executável lazbuild", null));
        panel.add(browseLazbuildButton, gbc);
        gbc.gridx = 3;
        JButton autoFindButton = new JButton("Auto");
        autoFindButton.addActionListener(e -> {
            String found = findLazbuild();
            if (found != null) {
                lazbuildPathField.setText(found);
                log("lazbuild encontrado: " + found);
            } else {
                log("⚠️  lazbuild não encontrado automaticamente");
            }
        });
        panel.add(autoFindButton, gbc);

        return panel;
    }

    private JPanel createControlPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));

        // Painel de botões
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        
        startButton = new JButton("Iniciar Build");
        startButton.addActionListener(e -> startBuild());
        buttonPanel.add(startButton);

        pauseButton = new JButton("Pausar");
        pauseButton.setEnabled(false);
        pauseButton.addActionListener(e -> togglePause());
        buttonPanel.add(pauseButton);

        stopButton = new JButton("Parar");
        stopButton.setEnabled(false);
        stopButton.addActionListener(e -> stopBuild());
        buttonPanel.add(stopButton);

        restartButton = new JButton("Reiniciar");
        restartButton.setEnabled(false);
        restartButton.addActionListener(e -> restartBuild());
        buttonPanel.add(restartButton);

        panel.add(buttonPanel, BorderLayout.WEST);

        // Status e progresso
        JPanel statusPanel = new JPanel(new BorderLayout(5, 5));
        statusLabel = new JLabel("Pronto");
        statusPanel.add(statusLabel, BorderLayout.CENTER);
        
        progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setVisible(false);
        statusPanel.add(progressBar, BorderLayout.EAST);

        panel.add(statusPanel, BorderLayout.CENTER);

        return panel;
    }

    private void browseFile(JTextField field, String title, String extension) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.setDialogTitle(title);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            field.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void browseDirectory(JTextField field) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Selecionar Diretório");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            field.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void startBuild() {
        String lpiPath = lpiPathField.getText().trim();
        String searchRoot = searchRootField.getText().trim();
        String excludePath = excludePathField.getText().trim();
        String lazbuildPath = lazbuildPathField.getText().trim();

        if (lpiPath.isEmpty() || searchRoot.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "Por favor, preencha o caminho do .lpi e o diretório de busca.",
                "Erro", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (lazbuildPath.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "Por favor, preencha o caminho do lazbuild ou use o botão 'Auto' para encontrar automaticamente.",
                "Erro", JOptionPane.ERROR_MESSAGE);
            return;
        }

        log("=== Iniciando build ===");
        log("Arquivo .lpi: " + lpiPath);
        log("Diretório de busca: " + searchRoot);
        log("lazbuild: " + lazbuildPath);
        if (!excludePath.isEmpty()) {
            log("Excluindo: " + excludePath);
        }

        List<String> excludePaths = excludePath.isEmpty() ? 
            List.of() : List.of(excludePath);

        builder = new LazarusBuilder(lpiPath, searchRoot, excludePaths, lazbuildPath);
        builder.setStatusListener(new BuildStatusListenerImpl());

        executor = Executors.newSingleThreadExecutor();
        isRunning = true;

        startButton.setEnabled(false);
        pauseButton.setEnabled(true);
        stopButton.setEnabled(true);
        restartButton.setEnabled(false);
        progressBar.setVisible(true);
        statusLabel.setText("Executando build...");

        executor.execute(() -> {
            builder.build();
            SwingUtilities.invokeLater(() -> {
                isRunning = false;
                startButton.setEnabled(true);
                pauseButton.setEnabled(false);
                stopButton.setEnabled(false);
                restartButton.setEnabled(true);
                progressBar.setVisible(false);
            });
        });
    }

    private void togglePause() {
        if (builder != null) {
            if (builder.isPaused()) {
                builder.resume();
                pauseButton.setText("Pausar");
                statusLabel.setText("Executando build...");
                log("Build retomado");
            } else {
                builder.pause();
                pauseButton.setText("Continuar");
                statusLabel.setText("Pausado");
                log("Build pausado");
            }
        }
    }

    private void stopBuild() {
        if (builder != null) {
            builder.stop();
            log("Build interrompido pelo usuário");
            statusLabel.setText("Interrompido");
        }
    }

    private void restartBuild() {
        stopBuild();
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        logArea.setText("");
        log("=== Reiniciando ===");
        startBuild();
    }

    private void log(String message) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(message + "\n");
            Logger.getInstance().info(message);
        });
    }

    /**
     * Tenta encontrar o lazbuild automaticamente em locais comuns.
     */
    private String findLazbuild() {
        // Primeiro, tenta encontrar no PATH usando 'which'
        try {
            Process process = new ProcessBuilder("which", "lazbuild").start();
            try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(process.getInputStream()))) {
                String path = reader.readLine();
                if (path != null && !path.trim().isEmpty()) {
                    java.io.File file = new java.io.File(path.trim());
                    if (file.exists() && file.canExecute()) {
                        return path.trim();
                    }
                }
            }
            process.waitFor();
        } catch (Exception e) {
            // Ignora
        }

        // Tenta usar 'whereis' no Linux
        try {
            Process process = new ProcessBuilder("whereis", "-b", "lazbuild").start();
            try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(process.getInputStream()))) {
                String line = reader.readLine();
                if (line != null && line.contains(":")) {
                    String[] parts = line.split(":");
                    if (parts.length > 1) {
                        String[] paths = parts[1].trim().split("\\s+");
                        for (String path : paths) {
                            java.io.File file = new java.io.File(path);
                            if (file.exists() && file.canExecute()) {
                                return path;
                            }
                        }
                    }
                }
            }
            process.waitFor();
        } catch (Exception e) {
            // Ignora
        }

        // Locais comuns do Lazarus no Linux
        String[] commonPaths = {
            "/usr/bin/lazbuild",
            "/usr/local/bin/lazbuild",
            "/opt/lazarus/lazbuild",
            "/opt/lazarus/bin/lazbuild",
            System.getProperty("user.home") + "/.lazarus/bin/lazbuild",
            System.getProperty("user.home") + "/lazarus/lazbuild",
            System.getProperty("user.home") + "/lazarus/bin/lazbuild",
            "/snap/lazarus/current/usr/bin/lazbuild"
        };

        for (String path : commonPaths) {
            java.io.File file = new java.io.File(path);
            if (file.exists() && file.canExecute()) {
                return path;
            }
        }

        return null;
    }

    private class BuildStatusListenerImpl implements LazarusBuilder.BuildStatusListener {
        @Override
        public void onBuildStarted() {
            log(">>> Iniciando compilação...");
        }

        @Override
        public void onBuildOutput(String line) {
            log(line);
        }

        @Override
        public void onUnitMissing(String unitName) {
            log("⚠️  Unit faltante detectada: " + unitName);
            SwingUtilities.invokeLater(() -> {
                statusLabel.setText("Unit faltante: " + unitName);
            });
        }

        @Override
        public void onUnitsFound(String unitName, List<String> foundPaths) {
            log("🔍 Units encontradas para " + unitName + ":");
            for (String path : foundPaths) {
                log("   - " + path);
            }
        }

        @Override
        public int onMultipleUnitsFound(String unitName, List<String> foundPaths) {
            final int[] selectedIndex = {-1};
            final Object lock = new Object();
            
            SwingUtilities.invokeLater(() -> {
                String[] options = foundPaths.toArray(new String[0]);
                int choice = JOptionPane.showOptionDialog(
                    Main.this,
                    "Múltiplas units encontradas para '" + unitName + "'. Escolha qual adicionar:",
                    "Selecionar Unit",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.QUESTION_MESSAGE,
                    null,
                    options,
                    options[0]
                );
                
                synchronized (lock) {
                    selectedIndex[0] = choice;
                    lock.notify();
                }
            });
            
            // Aguarda a seleção do usuário
            synchronized (lock) {
                try {
                    lock.wait();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return -1;
                }
            }
            
            int choice = selectedIndex[0];
            if (choice >= 0 && choice < foundPaths.size()) {
                log("✓ Unit selecionada: " + foundPaths.get(choice));
            } else if (choice == JOptionPane.CLOSED_OPTION) {
                log("✗ Seleção cancelada pelo usuário");
            }
            
            return choice;
        }

        @Override
        public void onUnitAdded(String unitPath) {
            log("✓ Unit adicionada: " + unitPath);
        }

        @Override
        public void onBuildSuccess() {
            log("✅ Build concluído com sucesso!");
            SwingUtilities.invokeLater(() -> {
                statusLabel.setText("Build concluído com sucesso!");
                JOptionPane.showMessageDialog(Main.this,
                    "Build concluído com sucesso!",
                    "Sucesso",
                    JOptionPane.INFORMATION_MESSAGE);
            });
        }

        @Override
        public void onBuildFailed(String reason) {
            log("❌ Build falhou: " + reason);
            SwingUtilities.invokeLater(() -> {
                statusLabel.setText("Build falhou: " + reason);
            });
        }

        @Override
        public void onBuildError(String error) {
            log("❌ Erro: " + error);
            SwingUtilities.invokeLater(() -> {
                statusLabel.setText("Erro: " + error);
            });
        }
    }

    public static void main(String[] args) {
        // Configura look and feel do sistema
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }

        SwingUtilities.invokeLater(() -> {
            Main app = new Main();
            app.setVisible(true);
        });
    }
}
