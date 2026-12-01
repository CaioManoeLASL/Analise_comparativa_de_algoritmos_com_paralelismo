#!/bin/sh
# Compila e executa (Linux/macOS). Uso: ./executar.sh benchmark the --amostras 5 --janela
cd "$(dirname "$0")"
java Compile.java || exit 1
java -Xmx2g -cp "out:lib/jocl-2_0_4.jar" Main "$@"
