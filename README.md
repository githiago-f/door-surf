# Door Surf

> A receita de porta gera 3 portas, e portas duplas só usam 2. A terceira vira **prancha de surf**.

Mod para **Minecraft 1.21.1 (Fabric)**. Requer o [Fabric API](https://modrinth.com/mod/fabric-api).
Combina bem com mods de câmera sobre o ombro, como o Shoulder Surfing Reloaded.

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

Para rodar o Gradle você precisa de Java 25 ou mais novo, por causa do Fabric Loom 1.19. O mod em si é compilado para Java 21.

```bash
./scripts/run-client.sh   # compila e abre o Minecraft de teste (mundo em ./run)
./scripts/build.sh        # gera build/libs/doorsurf-<versão>.jar
```

Para regerar a música (precisa de `numpy` e `soundfile`):

```bash
python tools/compose_music.py
```

Ajustes de física e de manobras ficam no topo de
[`DoorBoardEntity.java`](src/main/java/net/doorsurf/entity/DoorBoardEntity.java).

## Licença

MIT
