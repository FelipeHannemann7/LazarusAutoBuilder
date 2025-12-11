#!/bin/bash

# Script para executar o Lazarus Auto Builder

# Verifica se o Maven está instalado
if ! command -v mvn &> /dev/null; then
    echo "Erro: Maven não está instalado ou não está no PATH"
    exit 1
fi

# Compila o projeto
echo "Compilando o projeto..."
mvn clean compile

if [ $? -ne 0 ]; then
    echo "Erro na compilação"
    exit 1
fi

# Executa a aplicação
echo "Executando a aplicação..."
mvn exec:java -Dexec.mainClass="com.lazarusbuilder.Main"
