<p align="center">
  <img src="docs/logo.png" alt="Rainbow Gun" width="320">
</p>

<h1 align="center">Rainbow Gun</h1>

<p align="center">
  Una mod per <b>Minecraft 26.2</b> (NeoForge): un revolver a 7 colpi con proiettili arcobaleno,<br>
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

- **Rainbow Gun**: lingotti di ferro, diamante, frammento di ametista, lingotto d'oro e tronco di quercia scura scortecciato.
- **Proiettili** (4 alla volta): pepita d'oro + polvere da sparo + frammento di ametista + la tintura del colore.

## Requisiti

- Minecraft **26.2**
- NeoForge **26.2.0.95**
- Java **25**

## Compilare

```powershell
.\gradlew.bat build
```

Il jar finisce in `build/libs/`. Per provarla in sviluppo: `.\gradlew.bat runClient`.

## Licenza

Rilasciata sotto licenza [MIT](LICENSE).

---

Sviluppato da [Lucytek](https://github.com/Lucytek).
