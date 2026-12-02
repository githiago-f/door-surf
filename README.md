# Door Surf

> A receita de porta gera 3 portas, e portas duplas só usam 2. A terceira vira **prancha de surf**.

Mod para **Minecraft 1.21 até 26.3 (Fabric)**. Requer o [Fabric API](https://modrinth.com/mod/fabric-api).
Combina bem com mods de câmera sobre o ombro, como o Shoulder Surfing Reloaded.

### Qual jar usar

| Jar | Versões do Minecraft | Java |
|---|---|---|
| `doorsurf-<v>+1.21.1.jar` | 1.21 – 1.21.1 | 21 |
| `doorsurf-<v>+1.21.3.jar` | 1.21.2 – 1.21.3 | 21 |
| `doorsurf-<v>+1.21.4.jar` | 1.21.4 | 21 |
| `doorsurf-<v>+1.21.5.jar` | 1.21.5 | 21 |
| `doorsurf-<v>+1.21.8.jar` | 1.21.6 – 1.21.8 | 21 |
| `doorsurf-<v>+1.21.10.jar` | 1.21.9 – 1.21.10 | 21 |
| `doorsurf-<v>+1.21.11.jar` | 1.21.11 | 21 |
| `doorsurf-<v>+26.1.2.jar` | 26.1 – 26.1.2 | 25 |
| `doorsurf-<v>+26.2.jar` | 26.2 | 25 |
| `doorsurf-<v>+26.3.jar` | 26.3 | 25 |

## Como usar

| Onde | Porta | Como colocar |
|---|---|---|
| Água | qualquer porta de madeira | clique direito na superfície da água |
| Lava | porta de ferro | clique direito na superfície da lava |
| Gelo | qualquer uma das acima | clique direito em cima do gelo (Shift + clique coloca a porta normal) |

Debaixo d'água, ou mirando um bloco sólido, a porta funciona normalmente.
Clique direito na prancha para subir e Shift para descer. Ao subir, a câmera vai para 3ª pessoa.

### Controles

| Tecla | Na prancha | No ar |
|---|---|---|
| W / S | acelera / ré | frontflip / backflip |
| A / D | vira | giro (360, 720…) |
| Ctrl (correr) | turbo | grab |
| Espaço | segure e solte: ollie | — |
| R | — | kickflip |
| B | liga/desliga a música | |

### Regras

- **Água:** cerca de 14 m/s, 22 m/s com turbo. É mais rápida que o barco.
- **Gelo:** física igual à do barco. Desliza e fica rapidíssima.
- **Lava (porta de ferro):** muito lenta. A barra de **Calor** enche em 25 s e a porta derrete. Porta de madeira na lava pega fogo.
- **Bater ou aterrissar fora da água ou do gelo:** a prancha quebra e dropa a porta.
- **Manobras:** aterrisse alinhado para pontuar e ganhar impulso. Aterrissou torto, cai da prancha. Manobras seguidas formam combos e enchem a barra de **SUPER TURBO**.
- **Música:** "Door Ride", original, gerada por [`tools/compose_music.py`](tools/compose_music.py).

## Desenvolvimento

O projeto usa o [Stonecutter](https://stonecutter.kikugie.dev/) para gerar um jar por versão do
Minecraft a partir de um único código-fonte. O código usa os nomes oficiais da Mojang (na 26.1+ o jogo
não é mais ofuscado). Trechos que mudam entre versões ficam em comentários condicionais:

```java
//? if <1.21.2 {
this.spawnAtLocation(stack);
//?} else
/*this.spawnAtLocation(level, stack);*/
```

As versões ficam em `settings.gradle.kts`, e as dependências e faixas de compatibilidade de cada uma ficam em
`stonecutter.properties.toml`.

Para rodar o Gradle você precisa de Java 25 ou mais novo, por causa do Fabric Loom 1.19. O JDK de cada
versão do jogo (21 ou 25) é baixado automaticamente.

```bash
./scripts/run-client.sh 26.3        # abre o Minecraft de teste numa versão (padrão: 1.21.1)
./scripts/build.sh                  # gera os jars de todas as versões em build/libs/<versão do mod>/
./scripts/build.sh 1.21.1 26.3      # só algumas versões
./scripts/smoke-test.sh             # abre cada versão até o menu e verifica se o mod carrega sem erro
./scripts/mcp.sh 26.3 net.minecraft.world.entity.Entity hurt   # mostra assinaturas de uma classe do jogo
```

Para regerar a música (precisa de `numpy` e `soundfile`):

```bash
python tools/compose_music.py
```

Ajustes de física e de manobras ficam no topo de
[`DoorBoardEntity.java`](src/main/java/net/doorsurf/entity/DoorBoardEntity.java).

## Licença

MIT
