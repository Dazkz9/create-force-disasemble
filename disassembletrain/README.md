# Disassemble Train Command

Mod NeoForge 1.21.1 pour Create 6.0.x. Ajoute une commande qui desassemble le train que tu regardes, sans station.

## Utilisation

Regarde un wagon (ou reste a moins de 12 blocs), puis :

- `/disassembletrain` : desassemble le train
- `/disassembletrain <yOffset>` : meme chose, avec un decalage vertical de -8 a 8 blocs si les blocs apparaissent trop haut ou trop bas
- `/disassembletrain force` : ignore le test de vitesse (train bloque ou bugge)
- `/disassembletrain force <yOffset>` : les deux

Il faut etre operateur (niveau 2). Le train doit etre a plat et droit (meme regle que pour la station).

## Compiler

Il faut Java 21 et Gradle.

1. `gradle wrapper` (une seule fois)
2. `./gradlew build`
3. Le jar est dans `build/libs/disassembletrain-1.0.0.jar`. Mets-le dans le dossier `mods` avec Create 6.0.x.

## Attention

- Fais une sauvegarde du monde avant de tester.
- Le mod calcule lui-meme le point d'assemblage a partir de la position des wagons. Il n'a pas ete teste en jeu. Les blocs peuvent se retrouver decales d'un cran vertical : refais la commande avec un `yOffset` de 1 ou -1 sur une copie du monde.
- Sur une courbe ou une pente, Create refuse, ou les wagons peuvent se retrouver alignes en ligne droite. Utilise-le sur un troncon droit.
