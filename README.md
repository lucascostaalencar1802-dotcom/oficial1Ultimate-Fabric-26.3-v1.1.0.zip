# Oficial1Ultimate 1.1.0 — Fabric 26.3

Mod de servidor. Jogadores entram com o cliente vanilla; só o servidor precisa de Fabric Loader 0.19.5 e Fabric API 0.170.0+26.3. Java 25.

**Status:** esta versão **não foi compilada nem testada em jogo**. Rode o build e teste em uma cópia do servidor antes de usar.

## Compilar

Local: `gradle build` (Java 25, Gradle 9.6). O JAR sai em `build/libs/`.

GitHub: envie o **conteúdo** desta pasta para a raiz do repositório (a pasta `.github` precisa ficar na raiz), abra **Actions > Build Oficial1Ultimate > Run workflow** e baixe o artefato.

## Comandos dos jogadores

- `/o1 menu` — menu principal com ícones
- `/o1 leilao` — abre o leilão; `/o1 leilao vender <preço>` anuncia o item da mão
- `/o1 ajuda`, `/o1 perfil`, `/o1 saldo`, `/o1 ranking`, `/o1 conquistas`
- `/o1 profissao <construtor|ferreiro|minerador|fazendeiro|comerciante>`
- `/o1 titulo <texto>`
- `/o1 depositar <valor>`, `/o1 sacar <valor>`, `/o1 pagar <jogador> <valor>`, `/o1 diaria`
- `/o1 empresa criar <nome>`, `info <nome>`, `depositar <valor>`, `sacar <valor>`, `convidar <jogador>`, `aceitar <nome>`, `sair`
- `/o1 casa comprar <nome>`, `/o1 casa vender`
- `/o1 pet <cachorro|gato|lobo|raposa|papagaio>`, `/o1 pet chamar`, `/o1 pet guardar`
- `/o1 missoes lista`, `/o1 missoes resgatar <perfil|profissao|empresa|amizade>`
- `/o1 amigos lista`, `adicionar <jogador>`, `remover <jogador>`
- `/o1 reputacao <jogador>`
- `/o1 cidade candidatar`, `votar <jogador>`, `resultado`
- `/o1 terreno proteger <raio 4-32>`, `info`, `remover`
- `/o1 jornal ler`

## Administração (operador nível 2)

- `/o1 admin cela [raio 2-32]` — define a cela onde você está (padrão 4)
- `/o1 admin liberacao` — ponto usado se o local anterior não estiver disponível
- `/o1 admin prisao <jogador> <minutos>`
- `/o1 admin prisao-limpar <jogador>` — funciona também com jogador offline
- `/o1 admin dinheiro <jogador> <valor>`
- `/o1 admin eleicao finalizar`
- `/o1 admin anunciar <texto>`
- `/o1 admin boss invocar`

## Como funciona

**Leilão:** preço fixo (não há lances), pago com a carteira. O item fica retido no arquivo de dados. Máximo de 10 anúncios por jogador e 500 no total. Compra e cancelamento exigem um espaço livre no inventário. Cada operação grava o leilão e os jogadores no disco. Uma queda brusca exatamente durante a gravação ainda pode causar inconsistência: mantenha backups.

**Mascotes:** entidades vanilla sem IA própria, invulneráveis, movidas pelo mod. "Cachorro" é um lobo filhote; "lobo" é um lobo adulto. Atravessam obstáculos em vez de contorná-los.

**Prisão:** o tempo corre pelo relógio real, mesmo offline. A área é um raio em torno da cela, conferido uma vez por segundo. Preso não quebra nem usa blocos. Construa paredes em volta.

## Dados

`config/oficial1ultimate-data.json` (perfis, economia, leilão) é salvo a cada operação do leilão, a cada 5 minutos e ao desligar. `config/oficial1ultimate-world.json` guarda terrenos, jornal e prisão. Se um arquivo estiver corrompido, o mod não grava por cima dele e o leilão fica bloqueado.

## Limites

Casas são registros econômicos. A proteção de terreno cobre quebrar e colocar blocos e baldes, não explosões, baús ou pistões.
