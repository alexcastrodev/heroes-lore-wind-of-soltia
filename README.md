# JavaFX Port

Base inicial para portar `Heroes Lore Wind Of Soltia` para JavaFX sem mexer nos resources originais.

## Objetivo desta fase

- manter os assets proprietarios no diretório raiz original
- criar loaders Java para os formatos legados mais importantes
- arrancar uma app JavaFX separada com viewport virtual `240x320`
- validar o parsing com um probe simples antes de portar gameplay

## Estrutura

- `src/main/java/dev/soltia/port/resources`: loaders e acesso aos assets legados
- `src/main/java/dev/soltia/port/ui`: viewport e cena de diagnóstico
- `src/main/java/dev/soltia/port/app`: arranque JavaFX e ferramentas auxiliares

## Estado atual

- `.tdf`: parser implementado
- `.mph` + `.mpd`: parser/merger PNG implementado
- `lang.en-GB`: parser implementado
- `.mf`: parser de metadados da bitmap font implementado
- JavaFX: sequencia inicial com splash, title attract, musica MIDI e menu/help browser com molduras, textos e fontes do jogo

## Comandos

Se o JavaFX estiver disponível via Maven:

```bash
mvn javafx:run
```

Se fores correr pelo IntelliJ, usa a classe `dev.soltia.port.app.SoltiaPortLauncher`.
Nao uses `SoltiaPortApp` diretamente como main class, porque o launcher do Java pode falhar com a mensagem `JavaFX runtime components are missing`.

Para validar só os loaders sem JavaFX:

```bash
javac -d target/classes \
  src/main/java/dev/soltia/port/resources/*.java \
  src/main/java/dev/soltia/port/app/ResourceProbe.java
java -cp target/classes dev.soltia.port.app.ResourceProbe
```
