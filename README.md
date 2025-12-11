# Lazarus Auto Builder

Aplicação Java com interface gráfica Swing que automatiza o processo de build de projetos Lazarus, adicionando dinamicamente apenas as units necessárias para compilar o projeto.

## 🎯 Funcionalidades

- **Build Automatizado**: Executa `lazbuild` e captura erros automaticamente
- **Detecção de Units Faltantes**: Extrai o nome da unit faltante dos erros do compilador
- **Busca Inteligente**: Busca arquivos `.pas` no sistema de arquivos, respeitando exclusões
- **Adição Automática**: Adiciona diretórios das units aos Search Paths (OtherUnitFiles) do `.lpi` (XML-safe)
- **Seleção de Units Múltiplas**: Diálogo para escolher qual unit adicionar quando há múltiplas opções
- **Interface Gráfica**: Interface Swing com logs em tempo real, controles de pausa/continuação e reinício
- **Logging**: Logs gravados em arquivo externo com timestamp

## 📋 Requisitos

- Java 11 ou superior
- Maven 3.6 ou superior
- Lazarus instalado (o `lazbuild` pode ser encontrado automaticamente ou configurado manualmente)

## 🚀 Como Compilar

```bash
mvn clean compile
```

## 🎮 Como Executar

### Opção 1: Executar diretamente com Maven

```bash
mvn exec:java -Dexec.mainClass="com.lazarusbuilder.Main"
```

### Opção 2: Gerar JAR executável

```bash
mvn clean package
java -jar target/lazarus-auto-builder-1.0.0.jar
```

## 📖 Como Usar

1. **Inicie a aplicação**
2. **Configure os caminhos**:
   - **Arquivo .lpi**: Caminho completo para o arquivo do projeto Lazarus (ex: `/caminho/para/projeto.lpi`)
   - **Diretório de busca**: Diretório raiz onde buscar as units (ex: `/caminho/para/repositorio`)
   - **Excluir diretório**: Diretório a ser ignorado na busca (ex: `/caminho/para/vendor`)
   - **Caminho lazbuild**: Caminho para o executável `lazbuild` (ou use o botão "Auto" para encontrar automaticamente)
3. **Clique em "Iniciar Build"**
4. A aplicação irá:
   - Executar o build
   - Detectar units faltantes
   - Buscar e adicionar units automaticamente
   - Repetir até o build ser bem-sucedido ou não encontrar mais units

## 🧩 Estrutura do Projeto

```
src/main/java/com/lazarusbuilder/
├── Main.java              # Classe principal com interface gráfica
├── LazarusBuilder.java     # Lógica principal de build iterativo
├── ErrorParser.java        # Extração de units faltantes dos erros
├── UnitFinder.java         # Busca de arquivos .pas no sistema
├── LpiEditor.java          # Edição XML-safe do arquivo .lpi
└── Logger.java             # Gerenciamento de logs
```

## 🔍 Algoritmo

1. **Executar lazbuild**: Executa o comando `lazbuild` no arquivo `.lpi`
2. **Capturar erro**: Lê a saída do processo e identifica erros
3. **Extrair unit faltante**: Usa regex para extrair o nome da unit do erro
4. **Buscar unit**: Procura arquivo `.pas` correspondente no diretório de busca (respeitando exclusões)
5. **Adicionar diretório ao Search Path**: Edita o arquivo XML do projeto adicionando o diretório da unit aos Search Paths (OtherUnitFiles) com caminho relativo
6. **Repetir**: Volta ao passo 1 até compilar com sucesso ou não encontrar mais units

## 📝 Padrões de Regex para Extrair Units

A classe `ErrorParser` suporta os seguintes padrões de erro:

- `Illegal unit name: ACBrNFSe (expecting ACBRNFSEDANFSECLASS)` ⭐ **NOVO** - detecta conflito de cache de compilação
- `Unit StrUtilsEx searched but StrUtils found` (detecta conflito de nomes)
- `Cannot find ACBrNFe.Classes used by` (suporta namespaces com pontos)
- `Can't find unit ACBrNFe.Classes used by`
- `Unit not found: System.SysUtils`
- `Cannot find unit uDFeThread`
- `uDFeThread not found`
- `Unit 'ACBrNFe.Classes' not found`
- `Fatal: Cannot find unit ACBrNFe.Classes used by`

**Notas:**
- O regex `[\w.]+` captura nomes de units com pontos, suportando namespaces do Free Pascal como `ACBrNFe.Classes`, `System.SysUtils`, etc.
- Quando há erro "Illegal unit name", a aplicação busca a unit **esperada** (dentro dos parênteses), não a que foi encontrada. Isso resolve problemas de cache de arquivos `.ppu` desatualizados.

## 🛠️ Tecnologias Utilizadas

- **Java 11**: Linguagem de programação
- **Swing**: Interface gráfica
- **Maven**: Gerenciamento de dependências e build
- **Apache Commons IO**: Operações de arquivo
- **Java DOM API**: Manipulação XML do arquivo `.lpi`

## 📄 Logs

Os logs são gravados automaticamente em arquivos com o formato:
```
lazarus-builder-YYYYMMDD-HHMMSS.log
```

## ⚠️ Observações

- A aplicação tem um limite de 100 iterações para evitar loops infinitos
- Quando múltiplas units são encontradas, um diálogo permite escolher qual adicionar
- O processo pode ser pausado, continuado ou interrompido a qualquer momento
- **Simplificação**: A aplicação adiciona apenas o diretório da unit aos Search Paths (Default + BuildModes)
- Caminhos relativos são calculados automaticamente em relação ao diretório do arquivo `.lpi`
- **Logs filtrados**: Apenas mensagens importantes são exibidas (Fatal, Error, Compiling), ocultando Notes, Hints e Warnings de deprecation
- **Busca automática do lazbuild**: A aplicação tenta encontrar o `lazbuild` automaticamente usando:
  - Comando `which lazbuild`
  - Comando `whereis lazbuild`
  - Locais comuns de instalação do Lazarus
  - Use o botão "Auto" na interface para forçar uma nova busca

## 📝 Licença

Este projeto é fornecido como está, sem garantias.
