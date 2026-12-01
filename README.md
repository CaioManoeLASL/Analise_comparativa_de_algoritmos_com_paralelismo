# Análise comparativa de algoritmos com uso de paralelismo

Contagem de ocorrências de uma palavra em textos grandes, em Java, com três versões:
**SerialCPU**, **ParallelCPU** (pool de threads) e **ParallelGPU** (OpenCL via JOCL).

> Nome: Caio Manoel Matrícula: 2325393
> Repositório: _COLE AQUI O LINK DO GITHUB_

## Resumo

_(Escreva 1 parágrafo ao final, com os números reais da sua máquina: o que foi comparado,
qual versão venceu em cada tamanho de texto e por quê.)_

## Introdução

Contar quantas vezes uma palavra aparece em um texto é um problema "embaraçosamente paralelo":
o texto pode ser cortado em blocos independentes e a contagem final é a soma das contagens parciais.
Foram implementadas três abordagens:

| Método | Como funciona |
|---|---|
| `SerialCPU` | Um laço percorre o texto palavra por palavra e compara cada uma com a palavra buscada. |
| `ParallelCPU` | O texto é dividido em *N* blocos de tamanho igual; cada bloco é contado por uma tarefa de um `ExecutorService` (pool fixo de *N* threads) e os parciais são somados. |
| `ParallelGPU` | O texto é copiado para a GPU; cada *work-item* OpenCL conta um bloco de `chunk` bytes e grava o parcial em um vetor; a CPU soma os parciais. |

**Definição de palavra (igual nas três versões):** sequência de letras ASCII `a-z`/`A-Z`, sem diferenciar
maiúsculas de minúsculas; qualquer outro caractere separa palavras. Assim "the" não é contado dentro
de "other". Isso garante que as três versões retornem **exatamente a mesma contagem**
(o benchmark avisa com `DIVERGÊNCIA` se isso não acontecer).

**Fronteira entre blocos:** cada bloco conta só as palavras que *começam* nele (mesmo que terminem no bloco
seguinte). Nenhuma palavra é contada duas vezes nem perdida quando o corte cai no meio dela.

## Metodologia

- **Dados:** os três livros em `textos/` (Dracula ≈ 0,8 MB, Moby Dick ≈ 1,2 MB, Don Quixote ≈ 2,1 MB) e dois
  textos maiores criados concatenando os três livros e repetindo-os 10× e 40× (`Combinado_x10` ≈ 42 MB,
  `Combinado_x40` ≈ 168 MB), para observar o efeito do tamanho da entrada.
  _Atenção:_ o arquivo `DonQuixote` está em espanhol; a palavra "the" quase não aparece nele.
- **Amostras:** cada configuração roda 1 vez para aquecimento (descartada, por causa do JIT e dos caches)
  e depois **5 vezes** registradas (mínimo exigido: 3).
- **Configurações paralelas:** `ParallelCPU` com 1, 2, 4, … até o número de núcleos lógicos;
  `ParallelGPU` variando `chunk` (bytes por work-item): 32, 128, 512 e 2048.
- **Tempo medido:** `System.nanoTime()`. A leitura do arquivo não entra. No `ParallelCPU` entra a criação do pool.
  No `ParallelGPU` entram cópia para a GPU, kernel, leitura dos parciais e soma;
  a **inicialização do OpenCL** (plataforma, contexto, compilação do kernel) é feita uma vez e informada à parte.
- **Estatística:** média, desvio-padrão amostral, mínimo e **speedup** = média serial ÷ média da configuração
  (`resumo.csv`).
- **Saídas:** `resultados/resultados.csv` (todas as execuções), `resultados/resumo.csv` (estatísticas) e
  `resultados/graficos/*.png` (gerados com Swing/Java2D).

## Como executar

Requisitos: **JDK 17 ou superior** (não só o JRE) e, para a GPU, driver com suporte a OpenCL.

**Biblioteca necessária:** `jocl-2_0_4.jar`, já incluída em **`lib/`**. Não precisa instalar nada:
os scripts já a colocam no classpath. Se compilar manualmente, mantenha o jar em `lib/` e use:

```bash
# compilar
javac -cp lib/jocl-2_0_4.jar -d out src/*.java
# Linux/macOS
java -Xmx2g -cp "out:lib/jocl-2_0_4.jar" Main benchmark the
# Windows
java -Xmx2g -cp "out;lib\jocl-2_0_4.jar" Main benchmark the
```

Ou use os scripts (compilam e executam): `./executar.sh …` (Linux/macOS) ou `executar.bat …` (Windows).

```text
contar    <arquivo.txt> <palavra> [threads] [chunk]     # uma execução de cada versão
benchmark <palavra> [--amostras 5] [--escalas 10,40] [--textos textos] [--saida resultados] [--sem-gpu] [--janela]
graficos  [--saida resultados] [--janela]               # refaz os gráficos a partir do CSV
```

Exemplo de saída do `contar`:

```text
SerialCPU: 8104 ocorrências em 13.7 ms
ParallelCPU (4 threads): 8104 ocorrências em 39.6 ms
ParallelGPU (<sua GPU>, chunk=256): 8104 ocorrências em … ms (+ … ms de inicialização)
```

`--janela` abre os gráficos em uma janela Swing com uma aba por gráfico. Se não houver GPU/OpenCL, a versão
`ParallelGPU` é ignorada com um aviso e o restante roda normalmente.

## Resultados e Discussão

_(Rode `./executar.sh benchmark the --janela` na SUA máquina e cole aqui os gráficos e a tabela do
`resumo.csv`. Não use números de outra máquina.)_

![Comparação](resultados/graficos/1_comparacao_metodos.png)
![Threads](resultados/graficos/2_cpu_threads.png)
![Speedup](resultados/graficos/3_speedup.png)
![GPU](resultados/graficos/4_gpu_chunk.png)

Pontos para discutir com os seus dados:

- Em textos pequenos (≈1 MB) o custo fixo do paralelismo (criar threads; copiar dados para a GPU) costuma
  superar o ganho, e a versão serial pode ser a mais rápida.
- Com textos grandes, `ParallelCPU` tende a escalar até o número de núcleos físicos; depois disso (hyper-threading)
  o ganho diminui. Compare o gráfico 2 com o número de núcleos da sua CPU.
- Na GPU, a transferência dos dados pela PCIe pode dominar o tempo, já que a operação por byte é muito simples.
  Analise o efeito do `chunk` (gráfico 4): blocos pequenos geram muitos work-items; blocos grandes, poucos.
- Observe o desvio-padrão: amostras com desvio alto indicam ruído (outros processos, JIT, frequência da CPU).

## Conclusão

_(Qual abordagem foi melhor para cada tamanho de entrada, a partir de quantos MB o paralelismo compensou,
limitações do estudo e trabalhos futuros.)_

## Referências

- JOCL – Java bindings for OpenCL: http://www.jocl.org
- Khronos Group. *The OpenCL Specification*. https://www.khronos.org/opencl/
- Oracle. *Java SE API: java.util.concurrent.ExecutorService*. https://docs.oracle.com/en/java/javase/
- Textos de teste: Project Gutenberg (https://www.gutenberg.org)

## Anexos – Códigos

Todos em `src/`:

| Arquivo | Função |
|---|---|
| `SerialCPU.java` | Versão serial |
| `ParallelCPU.java` | Versão com pool de threads |
| `ParallelGPU.java` | Versão OpenCL/JOCL (contém o kernel) |
| `TextoUtil.java` | Definição de palavra e utilitários |
| `Benchmark.java` | Framework de teste (aquecimento, amostras, verificação de consistência) |
| `Estatistica.java`, `Csv.java`, `Registro.java`, `Resultado.java` | Estatística e CSV |
| `Grafico.java`, `Graficos.java` | Gráficos (Swing/Java2D) |
| `Main.java` | Linha de comando |

**Link do projeto no GitHub:** _COLE AQUI_
