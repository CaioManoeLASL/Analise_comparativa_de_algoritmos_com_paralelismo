# Análise comparativa de algoritmos com uso de paralelismo

Contagem de ocorrências de uma palavra em textos grandes, em Java, com três versões:
**SerialCPU**, **ParallelCPU** (pool de threads) e **ParallelGPU** (OpenCL via JOCL).

> Nome: Caio Manoel Matrícula: 2325393
> Repositório: https://github.com/CaioManoeLASL/Analise_comparativa_de_algoritmos_com_paralelismo.git

## Resumo

Esse Projeto irá comparar, em Java, três versões de contagem de palavras. Serial na CPU, paralela na CPU (pool de threads) e paralela na GPU (OpenCL/JOCL). Foram usados seis textos de 0,3 a 2,2 megabytes e dois maiores de 55 e 220 megabytes, com 5 amostras, em uma NVIDIA GeForce RTX 3050 e uma CPU de 12 núcleos. A versão mais rápida em todos os textos pequenos e médios foi a GPU. Nos textos grandes, a CPU com 12 threads e a GPU empataram, as dois são 6 vezes mais rápidas que a versão serial

## Introdução

Foram implementadas três abordagens:

| Método        | Como funciona                                                                                                                                                        |
| ------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `SerialCPU`   | Um laço percorre o texto palavra por palavra e compara cada uma com a palavra buscada.                                                                               |
| `ParallelCPU` | O texto é dividido em _N_ blocos de tamanho igual; cada bloco é contado por uma tarefa de um `ExecutorService` (pool fixo de _N_ threads) e os parciais são somados. |
| `ParallelGPU` | O texto é copiado para a GPU; cada _work-item_ OpenCL conta um bloco de `chunk` bytes e grava o parcial em um vetor; a CPU soma os parciais.                         |

**Definição de palavra (igual nas três versões):** sequência de letras ASCII `a-z`/`A-Z`, sem diferenciar
maiúsculas de minúsculas; qualquer outro caractere separa palavras. Assim "the" não é contado dentro
de "other". Isso garante que as três versões retornem **exatamente a mesma contagem**
(o benchmark avisa com `DIVERGÊNCIA` se isso não acontecer).

**Fronteira entre blocos:** cada bloco conta só as palavras que _começam_ nele (mesmo que terminem no bloco
seguinte). Nenhuma palavra é contada duas vezes nem perdida quando o corte cai no meio dela.

## Metodologia

- **Ambiente de teste:** CPU «PREENCHER modelo», 12 núcleos lógicos; «PREENCHER» GB de RAM; GPU NVIDIA GeForce
  RTX 3050; sistema operacional «PREENCHER (ex.: Windows 11)»; Java «PREENCHER (rode `java -version`)»;
  JOCL 2.0.4.
- **Dados:** seis textos em `textos/`, em ordem de tamanho: MarioGalaxy (≈ 0,28 MB), Pokemon (≈ 0,35 MB),
  GTA (≈ 0,48 MB), Dracula (≈ 0,89 MB), Moby Dick (≈ 1,28 MB) e Don Quixote (≈ 2,23 MB). Dracula e Moby Dick
  vêm do Project Gutenberg; MarioGalaxy, Pokemon e GTA «PREENCHER a origem, ex.: Internet Archive, e o tipo de
  texto». Além deles, foram criados dois textos maiores concatenando os seis textos e repetindo-os 10× e 40×
  (`Combinado_x10` ≈ 55 MB e `Combinado_x40` ≈ 220 MB), para observar o efeito do tamanho da entrada.
  _Atenção:_ o arquivo `DonQuixote` está em espanhol; a palavra "the" quase não aparece nele.
- **Palavra buscada:** "the" em todos os testes.
- **Amostras:** cada configuração roda 1 vez para aquecimento (descartada, por causa do JIT e dos caches)
  e depois **5 vezes** registradas (mínimo exigido: 3).
- **Configurações paralelas:** `ParallelCPU` com 1, 2, 4, 8 e 12 threads (até o número de núcleos lógicos);
  `ParallelGPU` variando `chunk` (bytes por work-item): 32, 128, 512 e 2048.
- **Tempo medido:** `System.nanoTime()`. A leitura do arquivo não entra. No `ParallelCPU` entra a criação do pool.
  No `ParallelGPU` entram cópia para a GPU, kernel, leitura dos parciais e soma;
  a **inicialização do OpenCL** (plataforma, contexto, compilação do kernel) é feita uma vez e informada à parte.
- **Estatística:** média, desvio-padrão amostral, mínimo e **speedup** = média serial ÷ média da configuração
  (`resumo.csv`).
- **Saídas:** `resultados/resultados.csv` (todas as execuções), `resultados/resumo.csv` (estatísticas) e
  `resultados/graficos/*.png` (gerados com Swing/Java2D). Nos gráficos, os tamanhos aparecem em MiB
  (1 MiB = 1.048.576 bytes), por isso diferem um pouco dos valores em MB deste texto.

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

Exemplo de saída do `contar` (`.\executar.bat contar textos\Dracula-165307.txt the`):

```text
«PREENCHER: cole aqui a saída real do comando acima, no seu computador»
```

`--janela` abre os gráficos em uma janela Swing com uma aba por gráfico. Se não houver GPU/OpenCL, a versão
`ParallelGPU` é ignorada com um aviso e o restante roda normalmente.

## Resultados e Discussão

Melhor tempo médio (ms) de cada versão e speedup sobre a serial:

| Texto         | Tamanho | Serial | Melhor CPU                 | Melhor GPU              |
| ------------- | ------- | ------ | -------------------------- | ----------------------- |
| MarioGalaxy   | 0,28 MB | 1,64   | 0,74 (4 threads) — 2,2×    | 0,63 (chunk 32) — 2,6×  |
| Pokemon       | 0,35 MB | 1,39   | 0,57 (4 threads) — 2,4×    | 0,58 (chunk 32) — 2,4×  |
| GTA           | 0,48 MB | 1,50   | 1,09 (8 threads) — 1,4×    | 0,61 (chunk 32) — 2,5×  |
| Dracula       | 0,89 MB | 2,79   | 1,30 (8 threads) — 2,1×    | 0,74 (chunk 128) — 3,8× |
| MobyDick      | 1,28 MB | 4,12   | 1,58 (8 threads) — 2,6×    | 0,90 (chunk 128) — 4,6× |
| DonQuixote    | 2,23 MB | 6,94   | 1,84 (8 threads) — 3,8×    | 1,61 (chunk 128) — 4,3× |
| Combinado_x10 | 55 MB   | 160,54 | 23,81 (12 threads) — 6,7×  | 22,70 (chunk 32) — 7,1× |
| Combinado_x40 | 220 MB  | 654,99 | 105,40 (12 threads) — 6,2× | 95,28 (chunk 32) — 6,9× |

![Comparação](resultados/graficos/1_comparacao_metodos.png)
![Threads](resultados/graficos/2_cpu_threads.png)
![Speedup](resultados/graficos/3_speedup.png)
![GPU](resultados/graficos/4_gpu_chunk.png)

**Tamanho do texto.** Quanto maior o tamanho do arquivo, maior o tempo de todas as versões, o número de ocorrências não implica. O Donquixote tem 188 ocorrências de "the" e mesmo assim levou mais tempo que o arquivo Pokemon, que tem 1084 ocorrências em um arquivo bem menor. Isso é esperado, pois é preciso que o texto inteiro seja percorrido pelas três versões.

**Versão paralela na CPU.** com uma única threa, a versão paralela fica atrás da serial, mais lenta, o que mostra o custo de criar o pool e fazer a divisão do trabalho. Com duas threads o tempo cai. Nos textos Grandes o ganho continua até 12 threads, embora a cada dobra de threads traz um ganho menor que a anterior. Nos textos menores o melhor número foi de 4 ou 8 threads, se usasse 12 piorava: o custo de coordenar as threads passa a pesar mais para um trabalho tão curto.

**Versão paralela na GPU.** Para os textos de até 2 MB a GPU foi mais rápida em quase todo caso. Agora para os textos maiores ela ficou empatada com a CPU de 12 threads (22,7 ms contra 23,8 ms no de 55 MB; 95,3 ms contra 105,4 ms no de 220 MB). Esses números **não incluem** a inicialização do OpenCL, que levou 223 ms nesta execução (e 612 ms em outra).
Se o programa rodasse uma única vez, essa inicialização faria a GPU perder no texto de 55 MB (22,7 + 223 ms contra 160 ms da serial) e só compensar no de 220 MB. Quando a GPU é reaproveitada em várias contagens a inicialização é paga.

**Efeito do `chunk` (bytes por work-item).** O `chunk` de 2048, nos textos menores, foi o pior. Com ele, o texto de 0,28 MB gera apenas cerca de 140 work-items, para ocupar uma GPU é muito pouco. Chunks pequenas geram mais work-items. Nos textos maiores não teve um padrão óbvio, então a escolha do `chunk` depende do tamanho da entrada e do ruído de medição.

**Limitações.** Os Tempos dos textos menores são de 1 a 5 milessegundos(ms), uma faixa que pequenas variações no sistema operacional já influenciam no resultado. As diferenças entre GPU e CPU nos textos maiores são cerca de 5% a 10%, muito pequenas e podem se encontrar dentro do desvio-padrão. Além disso, o tempo da GPU mede a cópia dos dados, execução e leitura do resultado juntos, então não se sabe ao certo o quanto vem da transferência e do processamento.

## Conclusão

Para textos menores de até alguns MB, a mais rápida foi a GPU, no entanto o ganho de ms é pequeno, quanto a inicialização do OpenCL só compensaria se fosse reutilizada. A versão paralela na CPU é com certeza uma ótima escolha geral, ela não depende de driver, de hardware específico e chega a speedups de 6 vezes em textos maiores. Para textos maiores, a CPU com todos os núcleos e a GPU tiveram um desempenho relativamente equivalente, então a escolha depende de qual recurso está livre e de GPU já estiver inicializada. Seria interesante para um trabalho futuro separar o tempo da transferência do tempo do kernel e testar textos ainda maiores

## Referências

- JOCL – Java bindings for OpenCL: http://www.jocl.org
- Khronos Group. _The OpenCL Specification_. https://www.khronos.org/opencl/
- Oracle. _Java SE API: java.util.concurrent.ExecutorService_. https://docs.oracle.com/en/java/javase/
- Textos de teste: Project Gutenberg (https://www.gutenberg.org) Internet Archive (https://archive.org)

## Anexos – Códigos

Todos em `src/`:

| Arquivo                                                           | Função                                                                  |
| ----------------------------------------------------------------- | ----------------------------------------------------------------------- |
| `SerialCPU.java`                                                  | Versão serial                                                           |
| `ParallelCPU.java`                                                | Versão com pool de threads                                              |
| `ParallelGPU.java`                                                | Versão OpenCL/JOCL (contém o kernel)                                    |
| `TextoUtil.java`                                                  | Definição de palavra e utilitários                                      |
| `Benchmark.java`                                                  | Framework de teste (aquecimento, amostras, verificação de consistência) |
| `Estatistica.java`, `Csv.java`, `Registro.java`, `Resultado.java` | Estatística e CSV                                                       |
| `Grafico.java`, `Graficos.java`                                   | Gráficos (Swing/Java2D)                                                 |
| `Main.java`                                                       | Linha de comando                                                        |

**Link do projeto no GitHub:** https://github.com/CaioManoeLASL/Analise_comparativa_de_algoritmos_com_paralelismo.git
