<div align="center">

<img src="docs/images/icon-256.png" width="80">

# LittleBigPlanet PS Vita para o AYN Thor e o Windows

**Nativo no AYN Thor, com as duas telas, e em PCs com Windows. Sem emulador.**

[English](README.md) · **Português**

<img src="docs/images/hero.jpg" alt="O jogo no Thor: o Sackboy no trem em cima, o painel traseiro na tela de baixo" width="70%">

</div>

> [!CAUTION]
> ## O jogo NÃO vem junto
> - **Nós não damos, não vendemos e não passamos link do jogo**, e não dizemos onde conseguir. Você precisa da **sua própria cópia** do *LittleBigPlanet PS Vita* (versão europeia).
> - **Conseguir os arquivos do jogo é por sua conta.** Por favor, não peça aqui: essas perguntas não serão respondidas.
> - O arquivo do sistema do PS Vita é o único que podemos indicar: é grátis, [no site da própria PlayStation](https://www.playstation.com/pt-br/support/hardware/psvita/system-software/).

## Índice

- [Baixar](#baixar)
- [Como instalar](#como-instalar)
- [Jogar online](#jogar-online): mesmo Wi-Fi ou pela internet, passo a passo
- [Novidades da 2.2](#novidades-da-22)
- [Novidades da 2.1](#novidades-da-21)
- [Novidades da 2.0.1](#novidades-da-201)
- [Novidades da 2.0: jogar no PC com Windows](#novidades-da-20-jogar-no-pc-com-windows)
- [Novidades da 1.9](#novidades-da-19)
- [O que é melhor que num emulador](#o-que-é-melhor-que-num-emulador)
- [Modelos do AYN Thor](#modelos-do-ayn-thor)
- [Controles](#controles)
- [Créditos e licença](#créditos-e-licença)

## Baixar

**1. Primeiro, o jogo.** É por sua conta: [quais arquivos e em que pasta pôr](#-primeiro-para-todo-mundo-monte-a-pasta).

**2. Depois, os nossos arquivos:**

| Você tem | Baixe | E siga |
|:--|:--|:--|
| 📱 **Só o Thor** | [LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk) | [Jeito 1](#jeito-1-tudo-no-thor) |
| 🪟 **O Thor e um PC com Windows** | [LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk) **+** [conversor para Windows](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet-Converter-Windows.zip) | [Jeito 2](#jeito-2-pc-com-windows) |
| 🖥️ **Um PC com Windows, para jogar nele** | [conversor para Windows](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet-Converter-Windows.zip) | [Jeito 4](#jeito-4-jogar-no-pc-com-windows) |
| 🍎 **O Thor e um Mac** | [LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk) **+** [conversor para Mac](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet-Converter-macOS.zip) | [Jeito 3](#jeito-3-mac) |

**Nenhum arquivo do jogo vem junto.**

## Como instalar

> [!IMPORTANT]
> **O `.apk` sozinho não faz nada.** Primeiro você precisa de **4 arquivos**: 3 do **jogo** e 1 do **PS Vita**.

### 🟡 Primeiro, para todo mundo: monte a pasta

Crie uma pasta nova com o nome **`LittleBigPlanet Arquivos`**. É a pasta do jogo, então ponha estes 4 arquivos nela:

| | Arquivo | O que é | Onde conseguir |
|:--|:--|:--|:--|
| 🎮 **Jogo** | `.pkg` (o maior) | O jogo LittleBigPlanet PS Vita, versão europeia (PCSF00021) | ❌ **Por sua conta**, da sua própria cópia |
| 🎮 **Jogo** | `.pkg` (o outro) | A atualização 1.22 do jogo | ❌ **Por sua conta** |
| 🎮 **Jogo** | `work.bin` ou um arquivo `.rif` | A licença da sua cópia, do seu próprio Vita | ❌ **Por sua conta** |
| ⚙️ **PS Vita** | `PSVUPDAT.PUP` | O sistema do PS Vita (3.74) | ✅ **[Baixe no site da PlayStation](https://www.playstation.com/pt-br/support/hardware/psvita/system-software/)**, grátis |

Tem que ficar assim (os `.pkg` podem ter qualquer nome):

```text
📁 LittleBigPlanet Arquivos
   ├── 🎮 jogo.pkg          o jogo
   ├── 🎮 atualizacao.pkg   a atualização 1.22
   ├── 🎮 work.bin          a licença
   └── ⚙️ PSVUPDAT.PUP      o sistema do PS Vita
```

### Agora escolha UM jeito

| O que você tem | Vá para |
|:--|:--|
| 📱 **Só o Thor** (o mais simples) | **[Jeito 1: tudo no Thor](#jeito-1-tudo-no-thor)** |
| 🪟 **Um PC com Windows** | **[Jeito 2: PC com Windows](#jeito-2-pc-com-windows)** |
| 🍎 **Um Mac** | **[Jeito 3: Mac](#jeito-3-mac)** |
| 🖥️ **Jogar no PC com Windows** | **[Jeito 4: jogar no PC com Windows](#jeito-4-jogar-no-pc-com-windows)** |

### Jeito 1: tudo no Thor

Não precisa de computador para converter. Tenha 10 GB livres, o carregador e internet.

<img src="docs/images/guide/thor-pt.gif" alt="Animação: como instalar no Thor, passo a passo" width="100%">

1. Ponha a pasta **LittleBigPlanet Arquivos**, com os **4 arquivos**, dentro da pasta **Download** do Thor.
2. No Thor, baixe o **[LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk)** e toque nele para instalar. Se o Android perguntar, permita.
3. Abra o jogo e toque em **Escolher pasta**.
4. Toque em **Download**, depois na sua pasta **LittleBigPlanet Arquivos**, depois em **USE THIS FOLDER** (usar esta pasta) e em **ALLOW** (permitir).
5. **Espere uns 25 minutos**, com o app aberto e o Thor carregando. Se fechar, abra de novo e ele continua.
6. Toque em **Jogar**. Pronto! Da próxima vez, é só abrir o jogo.

<details>
<summary>Ver todos os passos numa imagem só</summary>

<img src="docs/images/guide/thor-pt.jpg" alt="Animação: como instalar no Thor, passo a passo" width="100%">

</details>

### Jeito 2: PC com Windows

O PC converte, e depois você copia o resultado para o Thor. Tenha 7 GB livres e internet. Não precisa instalar nada no PC.

<img src="docs/images/guide/windows-pt.gif" alt="Animação: como converter num PC com Windows, passo a passo" width="100%">

1. **No PC:** confira se a pasta **LittleBigPlanet Arquivos** tem os **4 arquivos**.
2. Baixe **[o conversor para Windows](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet-Converter-Windows.zip)**. Clique nele com o botão direito e escolha **Extrair tudo**.
3. Abra a pasta, depois **converter**, e dê dois cliques em **LittleBigPlanet Converter.bat**. Se o Windows bloquear: **Mais informações** → **Executar assim mesmo**.
4. Escolha a sua pasta **LittleBigPlanet Arquivos** e aperte **OK**. Espere aparecer **Done** (pronto), de 10 a 30 minutos.
5. Junto dos seus arquivos agora existe uma pasta nova, **LittleBigPlanet Ready** (pronta): é o seu jogo, já convertido.
6. Ligue o Thor no PC com um cabo USB (no Thor, escolha **Transferência de arquivos**) e copie a **LittleBigPlanet Ready** para a pasta **Download** dele.
7. **No Thor:** baixe o **[LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk)** e toque nele para instalar. Se o Android perguntar, permita.
8. Abra o jogo e toque em **Escolher pasta** → **Download** → **LittleBigPlanet Ready** → **USE THIS FOLDER** (usar esta pasta) → **ALLOW** (permitir).
9. Espere copiar e toque em **Jogar**. Pronto!

<details>
<summary>Ver todos os passos numa imagem só</summary>

<img src="docs/images/guide/windows-pt.jpg" alt="Animação: como converter num PC com Windows, passo a passo" width="100%">

</details>

### Jeito 3: Mac

O Mac converte, e depois você copia o resultado para o Thor. Tenha 7 GB livres e internet.

<img src="docs/images/guide/mac-pt.gif" alt="Animação: como converter num Mac, passo a passo" width="100%">

1. **No Mac:** confira se a pasta **LittleBigPlanet Arquivos** tem os **4 arquivos**.
2. Instale o **[Python](https://www.python.org/downloads/)**, como qualquer programa.
3. Baixe **[o conversor para Mac](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet-Converter-macOS.zip)** e dê dois cliques nele para descompactar.
4. Abra a pasta, depois **converter**, e dê dois cliques em **LittleBigPlanet Converter.command**. Se o Mac bloquear: Ajustes do Sistema → Privacidade e Segurança → **Abrir Mesmo Assim**.
5. Escolha a sua pasta **LittleBigPlanet Arquivos**. Espere aparecer **Done** (pronto), de 10 a 30 minutos.
6. Junto dos seus arquivos agora existe uma pasta nova, **LittleBigPlanet Ready** (pronta): é o seu jogo, já convertido.
7. Copie a **LittleBigPlanet Ready** para a pasta **Download** do Thor, pelo cabo USB com o [OpenMTP](https://openmtp.ganeshrvel.com) (sozinho, o Mac não enxerga o Android) ou num cartão de memória.
8. **No Thor:** baixe o **[LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk)** e toque nele para instalar. Se o Android perguntar, permita.
9. Abra o jogo e toque em **Escolher pasta** → **Download** → **LittleBigPlanet Ready** → **USE THIS FOLDER** (usar esta pasta) → **ALLOW** (permitir).
10. Espere copiar e toque em **Jogar**. Pronto!

<details>
<summary>Ver todos os passos numa imagem só</summary>

<img src="docs/images/guide/mac-pt.jpg" alt="Animação: como converter num Mac, passo a passo" width="100%">

</details>

### Jeito 4: jogar no PC com Windows

O jogo roda no próprio PC, nativo. Qualquer placa de vídeo com Vulkan: NVIDIA, AMD ou Intel. Tenha 7 GB livres e internet.

1. Faça os passos 1 a 3 do [Jeito 2](#jeito-2-pc-com-windows).
2. Quando ele perguntar **Where will you play?**, aperte **1** (este PC), ou **3** para o PC e o Thor.
3. Espere até aparecer **Done** (de 10 a 30 minutos).
4. Abra o **LittleBigPlanet** pela área de trabalho. Na primeira vez, o menu do jogo mostra como jogar.

O jogo fica na pasta **LittleBigPlanet**, ao lado dos seus arquivos. Converter de novo depois mantém seus saves.

### Deu errado?

| O que acontece | O que fazer |
|:--|:--|
| **"Can't use this folder"** (não dá para usar esta pasta) | Você está na própria Download. Entre mais uma: toque em **LittleBigPlanet Arquivos** (ou **LittleBigPlanet Ready**) |
| **Diz que falta um arquivo** | Confira se os 4 arquivos estão na pasta e se o jogo é o europeu |
| **Depois de atualizar, ele pede para converter de novo** | Vindo da 1.5 ou anterior, o jogo precisa ser convertido mais uma vez (mesma pasta, mesmos passos). **Seus saves continuam** |
| **O Windows diz que o jogo ainda não está aí** | Rode o conversor e escolha **1** (este PC) |
| **O .apk não instala por cima de uma versão antiga** | A 1.0 e a 1.1 têm outra assinatura: desinstale a antiga antes (isso apaga os saves dela) |

> [!WARNING]
> O jogo convertido tem código da sua cópia: não o compartilhe.

## Jogar online

Jogue junto com um amigo, **na mesma casa** ou **longe**. Thor com Thor, Thor com PC com Windows, ou PC com PC: qualquer mistura funciona. Não precisa de conta nem de login.

**Resumindo:** os dois abrem o jogo → os dois vão ao planeta **Comunidade** → um toca em **Dive In!** → o outro toca em **Allow join**. Se vocês estão longe, antes liguem **Jogar pela internet** nos dois, com o mesmo **Código da sala**.

Toque numa parte abaixo para abrir.

<a id="online-1"></a>
<details>
<summary><b>1. Antes de jogar</b></summary>

<br>

Os dois jogadores precisam de:

- ✅ **O jogo aberto ao mesmo tempo.** Não dá para entrar no jogo de quem está com ele fechado.
- ✅ **A versão mais nova** deste port, nos dois.
- ✅ **Nomes diferentes** (configurações → **Online** → **Seu nome**).

**Onde ficam as configurações de Online**

- 📱 **Thor:** na tela de baixo, toque na **engrenagem** e depois em **Online**.
- 🖥️ **PC:** aperte **F10** (ou **Esc**) e depois **Online**.

O que você muda lá vale na hora. Só o **Seu nome** precisa reiniciar o jogo, e aparece um botão para isso.

</details>

<a id="online-2"></a>
<details>
<summary><b>2. Na mesma casa (mesmo Wi-Fi)</b></summary>

<br>

Não tem nada para configurar. Nem precisa de internet.

1. Os dois aparelhos no **mesmo Wi-Fi** (um PC no cabo do mesmo roteador também vale).
2. Os dois abrem o jogo e vão ao planeta **Comunidade**.
3. Um toca em **Dive In!**
4. O outro vê *"wishes to join you"* e toca em **Allow join**. Faça isso em até 10 segundos, senão o jogo recusa sozinho.
5. Pronto: o Sackboy do seu amigo aparece do lado do seu, com o nome em cima.

Os botões do jogo, como **Dive In!** e **Allow join**, aparecem no idioma do jogo; aqui estão em inglês.

Está no PC? Na primeira vez, o Windows pode perguntar se o jogo pode usar a rede: clique em **Permitir**.

</details>

<a id="online-3"></a>
<details>
<summary><b>3. Longe (pela internet)</b></summary>

<br>

**Nos dois aparelhos**, nas configurações de **Online**:

1. Ligue **Jogar pela internet**.
2. Em **Código da sala**, digitem **a mesma palavra**. Combinem antes por mensagem. Use algo incomum, tipo `SACKFESTA7`: quem digitar a mesma palavra cai com vocês.

**Depois, espere mais ou menos um minuto.** A primeira linha das configurações de Online diz o que está acontecendo:

| Aparece | Quer dizer |
|:--|:--|
| *internet desligada* | O jogo pela internet está desligado |
| *procurando jogadores na internet…* | Começando. Espere |
| *aberto na internet* | Pronto. Esperando o seu amigo |
| **Conectado a** *(nome do seu amigo)* | Vocês se acharam! |

**Quando aparecer Conectado ao seu amigo**, os dois vão ao planeta **Comunidade** e um toca em **Dive In!**, igual à parte 2.

**Nada depois de 2 minutos?** Vá para a parte 4.

</details>

<a id="online-4"></a>
<details>
<summary><b>4. Não se acham? Usem os endereços</b></summary>

<br>

Às vezes os dois jogos não conseguem se achar sozinhos. Aí você diz ao jogo onde o seu amigo está:

1. O seu amigo abre **Online → Endereço e roteador** (Thor) ou só **Online** (PC) e te manda o que aparece em **Seu endereço**. É algo assim: `203.0.113.7:36581`. No PC tem um botão **Copiar**.
2. Você digita em **Endereço de um amigo**. No Thor abre um teclado de números; no PC, digite e aperte Enter.
3. Alguns segundos depois deve aparecer **Conectado a** seu amigo.

Para ter mais chance, **os dois** digitam o endereço do outro.

> [!NOTE]
> O endereço pode mudar quando o roteador reinicia. Se um antigo parar de funcionar, peça de novo.

</details>

<a id="online-5"></a>
<details>
<summary><b>5. Ainda não funciona? Confira</b></summary>

<br>

| Problema | Tente isto |
|:--|:--|
| O Dive In fica procurando para sempre | Os dois jogos abertos, e o menu do PC ou do Thor mostrando **Conectado a** seu amigo. Os dois na versão mais nova |
| O seu amigo nunca aparece | Mesmo **Código da sala** nos dois? Os dois jogos abertos **agora**? |
| *"wishes to join you"* e depois nada | Toque em **Allow join** mais rápido (10 segundos) |
| Mesma casa, mas não se veem | Os dois no **mesmo** Wi-Fi (não um na rede de convidados). Ou liguem **Jogar pela internet** nos dois |
| Um de vocês está nos **dados móveis** (4G/5G) | A rede do celular muitas vezes bloqueia. Se der, jogue de um Wi-Fi de casa |
| *o roteador não deixou* (ao lado de **Abrir a porta do roteador sozinho**) | O seu roteador não abre portas sozinho. Muitas vezes funciona mesmo assim. Se não, veja a [página técnica](docs/ONLINE.pt-BR.md#abrir-a-porta-você-mesmo) |
| PC: ninguém nunca te acha | O Windows pode estar bloqueando o jogo. Procure no menu Iniciar por **Permitir um aplicativo pelo Firewall do Windows**, ache **LittleBigPlanet** e marque as duas caixas |

**Ainda travado?** Mande os registros dos dois jogadores numa [nova issue](https://github.com/aynthor-recomps/littlebigplanet-vita/issues):
- **Thor:** engrenagem → **Truques** → **Relatório de travamento** → **Salvar** (um `.zip` vai para Download).
- **PC:** **F10** → **Truques** → **Relatório de travamento** → **Abrir**, e mande o arquivo `nativ.log`.

</details>

Como funciona por dentro, portas e privacidade: **[a página técnica](docs/ONLINE.pt-BR.md)**.

## Novidades da 2.2

- 💬 **Balões limpos**: sem chiado colorido nem blocos em volta dos balões e botões.
- 💾 **Salvamento corrigido**: a mensagem de que as alterações do perfil não puderam ser salvas aparecia com o save certo. O jogo não o descarta mais.
- 🌐 **Mais fácil se encontrar em casa**: também com VPN no PC, Firewall do Windows rígido ou Wi-Fi que bloqueia anúncios. Nada para mudar no roteador.
- 🎮 **O Dive In funciona sem nenhuma fase na sua Comunidade.**
- 🏷️ **Endereço do amigo**: o menu avisa quando você digitou o seu próprio por engano.

**Os dois jogadores precisam da 2.2.** No PC, rode o novo conversor de novo. No Thor, instale o novo `.apk` por cima. Seus saves ficam.

## Novidades da 2.1

> [!IMPORTANT]
> **Thor:** instale por cima da 2.0, sem converter nada. **PC com Windows:** baixe o [conversor de Windows](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet-Converter-Windows.zip) de novo e rode: ele atualiza o jogo e **mantém os seus saves**.

- 🌐 **Online bem mais fácil** ([como jogar online](#jogar-online)):
  - Ligar **Jogar pela internet** vale na hora, sem reiniciar.
  - Mostra **com quem** você está conectado, pelo nome.
  - **Seu endereço** e **Endereço de um amigo**, agora também no Thor (Online → **Endereço e roteador**), para quando vocês não se acham.
  - **Abrir a porta do roteador sozinho**: o jogo pede ao roteador de casa para deixar os seus amigos entrarem (ligado por padrão).
- 🎮 **Escolha o seu controle** (PC): aba Controles, um cartão por controle. Uma guitarra ou bateria não vira mais o jogador 1, e joga o controle em que você aperta um botão.
- 👆 **Os dois toques no controle** (PC): segure **LT** e mire com um analógico em qualquer ponto da tela; aí **B** toca na frente e **A** atrás.
- 🎨 **Um menu novo** (PC, **F10** ou **Esc**): feito à mão, de papelão e feltro, com um **guia de boas-vindas** na primeira vez (dá para abrir de novo pelo menu) e cinco **tamanhos de menu**.
- 🏷️ **O `ntv_` antes do nome é opcional** (PC): desligue e use até 14 letras.
- ✨ **PC:** menos coisas surgindo do nada (os efeitos são preparados enquanto o jogo carrega, como no Thor), e caixas de texto desenhadas de outro jeito no Windows para corrigir bordas serrilhadas vistas em algumas placas NVIDIA.

## Novidades da 2.0.1

- 🛠️ **O conversor para Windows voltou a funcionar**: o da 2.0 parava no fim de toda montagem para PC (*sub-compilation of libzigc failed*). Baixe de novo e rode: ele continua de onde parou.
- 🎮 **Uma aba Controles** no menu do jogo (F10): todas as teclas e botões do controle lado a lado, do jeito que você configurou.
- 💡 **Onde fica o menu**: um aviso quando o jogo começa, e outro quando você liga um controle. O rodapé do menu diz como navegar com o que você está usando, e **Círculo / B** volta para o jogo.
- Thor e Mac: nada muda, nada para instalar.

## Novidades da 2.0: jogar no PC com Windows

- 🖥️ **LittleBigPlanet no Windows**, nativo, com qualquer placa de vídeo com Vulkan (NVIDIA, AMD ou Intel). O conversor monta o jogo no seu PC: [Jeito 4](#jeito-4-jogar-no-pc-com-windows).
- 🎮 **Jogar junto, PC e Thor**: o Dive In funciona entre eles, no mesmo Wi-Fi ou pela internet, como entre dois Thors.
- 📋 **As configurações da tela de baixo, no próprio menu do jogo** no PC: **F10** ou **Esc** (ou o botão PS / Xbox do controle). Geral, Imagem, Comunidade (importar e exportar fases, o mesmo `.zip` do Thor), Online, Truques e Ajuda, nos 13 idiomas do jogo.
- 🖱️ **Toque, toque atrás, inclinar e chacoalhar** com mouse, teclado ou controle: veja [Controles](#controles).
- Thor: instale por cima da 1.9, nada para converter.

## Novidades da 1.9

> [!IMPORTANT]
> Vindo da 1.5.1 até a 1.8: só instalar por cima, não precisa converter. Da 1.2 até a 1.5: instale por cima e **converta o jogo mais uma vez** (o app pede; mesma pasta de antes). **Seus saves continuam.**

<img src="docs/images/wifi-play.jpg" alt="Dois jogadores na mesma fase: o Thor e a versão de Mac, no mesmo Wi-Fi" width="70%">

- 🎮 **Jogue junto**, Thor com Thor ou com a versão de PC / Mac. Os dois no jogo: um toca **Mergulhar!** (Dive In) no planeta Comunidade, o outro recebe *"wishes to join you"* e toca **Allow join**.
  - 📶 **Mesmo Wi-Fi**: funciona direto, sem internet.
  - 🌐 **Pela internet** (novo): na tela de baixo, a engrenagem e depois a aba **Online**. Os dois ligam **Jogar pela internet**, digitam o mesmo **Código da sala** e reiniciam o jogo. Sem servidor e sem Sony: os dois Thors se acham direto. Alguns roteadores e redes de celular não deixam passar.
- 🏷️ **Nomes acima dos Sackboys** de quem joga com você: pequenos, na cor de cada jogador, menores quando a câmera está longe. Liga/desliga na aba **Online**, onde você também escolhe **Seu nome**.
- 📦 **Comunidade**: **Publique** suas fases da Lua, **Exporte** uma como `.zip` em *Download*, **Importe** a de um amigo. Sem nada para exportar ainda, a aba mostra como chegar lá (e como abrir a Lua).

**Ainda em aberto:** a mensagem "Recent changes to your profile could not be saved" depois de jogar uma fase da Lua (o save é gravado mesmo assim). Se algo parecer errado, [conte para a gente](https://github.com/aynthor-recomps/littlebigplanet-vita/issues).

## O que é melhor que num emulador

- 🎮 **Código nativo**: o jogo do Vita traduzido para ARM ([Nativ](https://github.com/TheLostPantheon/nativ)). 30 fps, a taxa do próprio jogo.
- 🖥️ **O dobro da resolução do Vita** na tela de cima, ocupando ela inteira.
- 📱 **O painel traseiro é a tela de baixo**, com os quatro símbolos do Vita; eles acendem onde você toca. Ou segure **L2** e toque na tela de cima.
- 🎨 **Três temas** para a tela de baixo: **Automático** (muda com a fase, o Pod, os planetas e o carregamento), **Black Piano** (preto de verdade) e **Branco**.
- 🔄 **Sensor de movimento**: as fases que pedem para inclinar o Vita usam o sensor do Thor. Prefere não girar? Segure **R2** e empurre um analógico. **L2 + R2** chacoalha.
- 🔊 **Som limpo**, direto para o alto-falante do Thor.
- ⏳ **Sem congelamentos longos**: os efeitos são preparados enquanto o jogo carrega e ficam guardados, então cada lugar faz isso uma vez. Se algo precisar esperar, aparece um cenário de papelão animado em vez de uma imagem parada.
- ⏩ **Pular a intro e as falas** se quiser (Truques, desligado de fábrica): direto para o jogo, e filmes e cenas terminam sozinhos.
- 🌍 **13 idiomas, textos e vozes**, trocados nas configurações, que mudam junto: inglês, francês, alemão, italiano, espanhol, português, holandês, russo, polonês, sueco, dinamarquês, norueguês e finlandês.
- ⚙️ **Três botões na tela de baixo**: **Visual do touchpad** (símbolos, suas imagens, a cor dos botões), **Truques** (pular a intro, pular as falas, desbloquear todos os níveis, liberar a Lua) e **Configurações**: **Geral** (idioma, volume, tema, vibração, sensor de movimento), **Imagem** (resolução, nitidez, 60 fps, mostrar FPS), **Comunidade**, **Online** e **Ajuda**.
- 🧪 **60 fps (experimental)**, desligado de fábrica: o jogo continua a 30, e o Thor cria um quadro no meio. Fica mais liso, mas os botões respondem um pouco depois e gasta mais bateria.
- 🧵 **Direto para o jogo**: sem login e nada enviado à Sony. A Comunidade é respondida pelo próprio Thor.

<img src="docs/images/loading.jpg" alt="A tela de carregamento: um cenário artesanal de papelão" width="60%">

## Modelos do AYN Thor

| Modelo | Chip | RAM | Situação |
|:--|:--|:--|:--|
| **Thor Max** / **Pro** / **Thor** | Snapdragon 8 Gen 2 | 16 / 12 / 8 GB | 🟢 Testado num Thor Pro: 30 fps em 2× |
| **Thor Lite** | Snapdragon 865 | 8 GB | 🟡 Ainda não testado. Se ficar lento, diminua a **Resolução** nas configurações |

Testado nas primeiras fases até agora. A primeira visita a uma fase pode ter pausas curtas.

## Controles

| Thor | No jogo |
|:--|:--|
| Botões, analógicos, direcional | Como no Vita (o botão de baixo é o ✕) |
| L1 / R1 | L / R |
| Tela de cima | A tela de toque do Vita |
| Tela de baixo, ou **L2** + tela de cima | O painel traseiro |
| Inclinar o Thor, ou **R2** + um analógico | O sensor de movimento do Vita |
| **L2 + R2** juntos, ou chacoalhar o Thor | Chacoalhar o Vita |
| Os três botões, na tela de baixo, ou **Select + Start** | Visual do touchpad, Truques, Configurações (o jogo pausa) |

| PC com Windows | No jogo |
|:--|:--|
| **WASD**, **Espaço** (✕), **R** (agarrar), **Q** (L), **Enter** (Start), setas (direcional) | Como no Vita. Troque qualquer tecla no menu: Geral → Configurações avançadas |
| Um controle | Como no Vita. **LB / RB** = L / R |
| **Botão esquerdo do mouse**, ou **LT** + um analógico + **B** | A tela de toque do Vita |
| **Botão direito do mouse**, ou **Ctrl** + clique, ou **LT** + um analógico + **A** | O painel traseiro |
| **Shift** + **WASD**, ou **RT** + um analógico, ou um controle com sensor | O sensor de movimento do Vita |
| **Shift + Ctrl**, ou **LT + RT** | Chacoalhar o Vita |
| **F10** ou **Esc**, ou o botão PS / Xbox | O menu do jogo (o jogo pausa). A aba **Controles** mostra todas as teclas e botões como você configurou |
| **F11** ou **Alt + Enter** | Tela cheia |

## Créditos e licença

Feito com o [Nativ](https://github.com/TheLostPantheon/nativ), de TheLostPantheon; o lado Android vem do [doa5-v-arm](https://github.com/hjcoggan/doa5-v-arm), de hjcoggan. Este port acrescenta o lado do Thor ([nativ/](nativ), [patches/](patches)) e o [conversor](converter). E todos em [THIRD_PARTY.md](THIRD_PARTY.md).

Licença: [GPL-2.0 ou posterior](LICENSE). Para compilar: [docs/BUILD.md](docs/BUILD.md).

LittleBigPlanet pertence à Sony Interactive Entertainment. Parte de [AYN Thor Dual-Screen Games](https://github.com/aynthor-recomps/aynthor-dualscreen-recomps). Sem ligação com a Sony ou a AYN.
