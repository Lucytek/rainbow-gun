<p align="center">
  <img src="docs/logo.png" alt="Rainbow Gun" width="320">
</p>

<h1 align="center">Rainbow Gun</h1>

<p align="center">
  Una mod per <b>Minecraft 26.2</b> (NeoForge e Fabric): un revolver a 7 colpi con proiettili arcobaleno,<br>
  ognuno con il suo potere, e finali cinematici quando li combini.
</p>

---

## Cosa fa

- **Un revolver a 7 camere** con modello 3D animato: sparo, ricarica colpo per colpo, bossoli espulsi, ispezione.
- **7 proiettili, 7 poteri**

  | Proiettile | Effetto |
  |---|---|
  | 🔴 Rubino | Incendia il bersaglio |
  | 🟠 Ambra | Esplosione concussiva e knockback |
  | 🟡 Topazio | Fulmine che disorienta |
  | 🟢 Smeraldo | Radici che lo tengono fermo |
  | 🔵 Zaffiro | Brina che rallenta |
  | 🟣 Gravità (indaco) | Lo solleva per un attimo |
  | 🟪 Ametista | Danno del vuoto, chiude il Prisma |

- **Prisma completo**: spara i 7 colori in ordine sullo stesso bersaglio e parte il finale arcobaleno, con cinematica, colonna di luce e pioggia di fiori.
- **Ricarica intelligente**: riempie solo le camere vuote. Se non hai tutti i colori alterna quelli che hai, oppure carica un solo colore.
- **Mini finali a colore singolo**: carica il tamburo con un solo colore e colpisci lo stesso mob 7 volte di fila. Ogni colore ha la sua morte cinematica:
  - **Rosso**: una fenice in picchiata, il mob resta carbonizzato e si sbriciola in cenere.
  - **Arancione**: sparato in cielo come un razzo, esplode come un fuoco d'artificio e i pezzi ricadono fumanti.
  - **Giallo**: una sfera elettrica lo solleva e lo folgora, mostrando lo scheletro ai raggi X.
  - **Verde**: il terreno si apre e le radici lo stritolano trascinandolo sotto.
  - **Blu**: imprigionato in un cristallo di ghiaccio, la statua congelata crolla e si frantuma.
  - **Indaco**: orbita attorno a un punto di luce e viene stirato dentro di esso.
  - **Viola**: una crepa si apre nell'aria e il mob si sbriciola in cubetti risucchiati dentro.

## Screenshot

| | |
|---|---|
| ![Prisma completo](docs/screenshots/finale-1-arcobaleno.png) | ![Impatto del prisma](docs/screenshots/finale-3-impatto.png) |
| ![Pioggia di fiori](docs/screenshots/finale-4-fiori.png) | ![Terza persona](docs/screenshots/terza-persona.png) |
| ![Rosso completo](docs/screenshots/rosso-fenice-carbonizzato.png) | ![Arancione completo](docs/screenshots/arancione-fuoco-artificio.png) |
| ![Verde completo](docs/screenshots/verde-radici.png) | ![Blu completo](docs/screenshots/blu-statua-ghiaccio.png) |
| ![Indaco completo](docs/screenshots/indaco-orbita.png) | ![Viola completo](docs/screenshots/viola-crepa.png) |

## Comandi

| Tasto | Azione |
|---|---|
| Tasto destro | Spara |
| `R` | Ricarica |
| `V` | Cambia modalità munizioni (Arcobaleno → Rosso → … → Viola) |
| `F` | Ispeziona l'arma |

I tasti si possono cambiare in *Opzioni → Controlli*.

## Crafting

Sette colpi a segno uccidono qualunque cosa, quindi la pistola si costruisce a fine gioco e ogni proiettile costa.

**Rainbow Gun**: serve aver sconfitto un Wither.

| | | |
|---|---|---|
| Lingotto di netherite | Lingotto di netherite | Lingotto di netherite |
| Blocco di diamante | Stella del Nether | Blocco d'oro |
| | Tronco di quercia scura scortecciato | Lingotto di netherite |

**Proiettili**, 2 alla volta:

| | | |
|---|---|---|
| | Diamante | |
| Polvere da sparo | *Nucleo* | Frammento di ametista |
| | Lingotto d'oro | |

| Proiettile | Nucleo |
|---|---|
| 🔴 Rubino | Verga di blaze |
| 🟠 Ambra | TNT |
| 🟡 Topazio | Parafulmine |
| 🟢 Smeraldo | Smeraldo |
| 🔵 Zaffiro | Ghiaccio blu |
| 🟣 Gravità | Membrana di phantom |
| 🟪 Ametista | Guscio di shulker |

## Come si installa

Scarica il jar per il tuo loader dalla pagina [Releases](https://github.com/Lucytek/rainbow-gun/releases) e mettilo nella cartella `mods`.

| | NeoForge | Fabric |
|---|---|---|
| Minecraft | **26.2** | **26.2** |
| Loader | NeoForge **26.2.0.95** o successivo | Fabric Loader **0.20.1** o successivo |
| Altre mod | nessuna | [Fabric API](https://modrinth.com/mod/fabric-api) **0.161.1** o successiva |
| Java | **25** | **25** |

Su un server la mod va installata sia sul server sia su ogni giocatore, con lo stesso loader.

## Compilare

```powershell
.\gradlew.bat build
```

I jar finiscono in `neoforge/build/libs/` e `fabric/build/libs/`. Per provarla in sviluppo: `.\gradlew.bat :neoforge:runClient` oppure `.\gradlew.bat :fabric:runClient`.

## Com'è organizzato il codice

Quasi tutto è in `common/` ed è uguale per i due loader; `neoforge/` e `fabric/` lo collegano ciascuno ai propri eventi.

| Cartella | Ruolo |
|---|---|
| `common/` | La mod: arma, effetti, finali, suoni, texture, ricette |
| `neoforge/` | `RainbowGunNeoForge` e `NeoForgeClient` (avvio ed eventi), `NeoForgePlatform` |
| `fabric/` | `RainbowGunFabric` e `FabricClient` (avvio ed eventi), `FabricPlatform`, più i mixin dove Fabric non ha un evento |

Dentro `common/src/main/java/com/rainbowgun`:

| File | Ruolo |
|---|---|
| `RainbowGun`, `RainbowGunItem` | Registrazioni e l'arma |
| `platform/Platform` | Le poche cose che NeoForge e Fabric fanno in modo diverso |
| `Round`, `Drum`, `PrismMarks` | I 7 colori, il tamburo, i segni lasciati sul bersaglio |
| `Scheduler`, `GunTimings` | Azioni ritardate e durate delle animazioni |
| `effect/PrismEffects` | Lato server di uno sparo: mira, combinazioni, danno |
| `effect/RoundEffects`, `TargetState` | Cosa fa ogni proiettile e cosa sta subendo il bersaglio |
| `effect/PrismFinale`, `MiniFinale`, `MiniFinaleSounds` | I finali lato server |
| `effect/FinaleTimeline` | Tempi e misure dei finali, condivisi tra server e client |
| `net/` | Pacchetti tra server e client (elenco in `Payloads`) |
| `client/RainbowGunClient` | Tasti, HUD, rinculo e clic: i metodi che i loader chiamano dai loro eventi |
| `client/gun/`, `client/render/` | Modello, animazioni e disegno dell'arma |
| `client/fx/` | Effetti dei singoli proiettili (`FireAura`, `Blast`, `Bolt`, `Roots`, `Ice`, `Lift`, `VoidBurst`) e di sparo |
| `client/fx/trail/` | Le scie dei colpi in 3D: `Trail` è la base comune, poi una classe per colore; `ShotPath` è la traiettoria |
| `client/fx/Solid`, `Glow` | Forme 3D ombreggiate e bagliori con volume, usati da scie e impatti |
| `client/finale/` | Cinematica del Prisma completo: scena, cielo, nubi, raggio, impatto, titolo, camera |
| `client/mini/` | Mini finali: una scena per colore (`PhoenixScene`, `FireworkScene`, ...), più corpo, corpo a pezzi (`BodyChunks`), particelle, titolo e camera |
| `client/Dev*`, `AutoTestFlag` | Prove automatiche, attive solo in sviluppo |
| `mixin/` | Agganci a cielo e finestra del gioco (quello della camera è in ogni loader) |
| `tools/` (nella cartella principale) | Generatori di suoni, texture e modelli |

## Licenza

Rilasciata sotto licenza [MIT](LICENSE).

---

Sviluppato da [Lucytek](https://github.com/Lucytek).
