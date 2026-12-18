# Jogar online: como funciona

[English](ONLINE.md) · **Português** · [Voltar ao README](../README.pt-BR.md#jogar-online)

O passo a passo está no [README](../README.pt-BR.md#jogar-online). Esta página é para os curiosos, e para quem precisa abrir uma porta na mão.

## Índice

- [Como dois jogos se acham](#como-dois-jogos-se-acham)
- [Cada configuração de Online](#cada-configuração-de-online)
- [Portas](#portas)
- [Abrir a porta você mesmo](#abrir-a-porta-você-mesmo)
- [Quando não conecta](#quando-não-conecta)
- [O que é compartilhado, e com quem](#o-que-é-compartilhado-e-com-quem)

## Como dois jogos se acham

- **Na mesma rede:** cada jogo chama na rede local a cada segundo (UDP 36580, grupo multicast `239.255.86.80`), e os outros respondem. Ele chama em todas as redes do aparelho (uma VPN não esconde a de casa); enquanto não há ninguém conectado, também chama cada endereço da rede de casa (UDP 36581), para Wi-Fi ou firewall que bloqueia a chamada. Nada sai de casa.
- **Pela internet:** cada jogo se anuncia na **DHT do BitTorrent**, um grande diretório público que muitos programas usam para se achar, sob uma chave feita da identificação do jogo. Depois pergunta à DHT quem mais se anunciou lá. Quando dois jogos ficam sabendo um do outro, os dois mandam pacotes um para o outro no mesmo momento. Isso abre uma porta nos dois roteadores ("hole punching").
- **Endereço de um amigo:** o jogo também manda pacotes direto para cada endereço digitado em **Endereço de um amigo**, a cada 2 segundos, até um responder.
- **A porta do roteador:** com **Abrir a porta do roteador sozinho** ligado (o padrão), o jogo pede ao roteador de casa para encaminhar a porta dele (UPnP), enquanto o jogo pela internet está ligado. Com a porta encaminhada, os outros jogos chegam ao seu direto, até de redes onde o hole punching falha.

Depois que dois jogos se conectam, tudo entre eles passa por essa ligação: a busca de salas, o Dive In e o próprio jogo. Não existe servidor nosso nem da Sony: os menus da Comunidade são respondidos pelo seu próprio aparelho.

## Cada configuração de Online

| Configuração | Thor | PC | O que faz | Quando vale |
|:--|:--:|:--:|:--|:--|
| **Jogar pela internet** | ✅ | ✅ | Desligado: só jogadores da sua rede. Ligado: também na internet (DHT) | Na hora |
| **Código da sala** | ✅ | ✅ | Só quem tem o mesmo código (letras e números, até 16, maiúscula ou minúscula tanto faz) se vê. Vazio: você vê todo mundo que também está sem código | Na hora |
| **Seu nome** | ✅ | ✅ | O que os outros veem. Vazio: um nome inventado, tipo `ntv_5JH962` | No próximo início |
| **ntv_ antes do meu nome** | — | ✅ | Ligado (padrão): `ntv_` + até 10 letras, igual ao Thor. Desligado: só o seu nome, até 14. É só uma etiqueta: não é preciso para jogar junto | No próximo início |
| **Nomes acima dos Sackboys** | ✅ | ✅ | O nome dos outros em cima dos Sackboys. Desligado no Thor: toque em **L** para ver | Na hora |
| **Seu endereço** | ✅ | ✅ | O seu endereço público e a porta, como a internet vê. Thor: em **Endereço e roteador** | Ao vivo |
| **Endereço de um amigo** | ✅ | ✅ | `endereço:porta`, vários separados por vírgula. O jogo fica chamando todos | Na hora |
| **Abrir a porta do roteador sozinho** | ✅ | ✅ | UPnP, enquanto o jogo pela internet está ligado. Ao lado: *perguntando ao roteador…*, *aberta* ou *o roteador não deixou* | Na hora |

## Portas

| Porta | Para quê |
|:--|:--|
| **UDP 36581** | Tudo entre dois jogos conectados. Se outra cópia no mesmo aparelho já está nela, a próxima (36582…) |
| **UDP 36580** | Achar os outros na rede local (multicast `239.255.86.80`) |

O roteador pode mostrar o seu jogo em outra porta de fora (por exemplo `17465`): é normal, e o **Seu endereço** já mostra a de fora.

## Abrir a porta você mesmo

Só é preciso quando não conecta e o roteador disse não ao **Abrir a porta do roteador sozinho**.

1. Ache o endereço local do aparelho. No Windows: `ipconfig`, a linha IPv4 (ex.: `192.168.1.20`). No Thor: configurações do Android → Wi-Fi → a sua rede.
2. Abra a página do seu roteador (muitas vezes `192.168.1.1` ou `192.168.0.1`) e procure **Encaminhamento de portas**, **Servidor virtual** ou **NAT**.
3. Encaminhe a **UDP 36581** para esse endereço local, porta **36581**.
4. Melhor ainda: dê ao aparelho um endereço local fixo no roteador (**reserva de DHCP**), para a regra continuar valendo.

No PC, o `settings.ini` do jogo (na pasta **LittleBigPlanet**, com o jogo fechado) também aceita:

| Linha | O que faz |
|:--|:--|
| `online_port = 40000` | Usar outra porta (aí encaminhe essa) |
| `online_upnp = 0` | Nunca pedir ao roteador para abrir uma porta |
| `online_peers = 203.0.113.7:36581` | O mesmo que **Endereço de um amigo** |

## Quando não conecta

O hole punching funciona com a maioria dos roteadores de casa. Ele falha quando **os dois** jogadores estão atrás de um roteador que escolhe uma porta de fora nova para cada destino. Isso é comum nos **dados móveis (4G/5G)** e nos endereços compartilhados de algumas operadoras (**CGNAT**). Aí um dos dois precisa de uma porta encaminhada (sozinha ou na mão), ou de uma conexão de casa comum.

Um firewall que bloqueia UDP também impede. No Windows, permita o **LittleBigPlanet** em *Permitir um aplicativo pelo Firewall do Windows*.

## O que é compartilhado, e com quem

- **Tudo entre dois jogos é criptografado** (chaves X25519, XChaCha20-Poly1305). Ninguém no meio consegue ler, e nenhum jogo consegue se passar por outro.
- **Na DHT:** o seu endereço público e a porta, sob a chave do jogo, enquanto o jogo pela internet está ligado. Qualquer um que consulte essa chave pode ver, como em qualquer jogo que conecta os jogadores direto. O seu nome e o código da sala nunca vão para lá.
- **Para os jogadores com quem você se conecta:** o seu nome e o seu código da sala.
- **Para a Sony:** nada.
- **O roteador:** com **Abrir a porta do roteador sozinho** ligado, a porta 36581 do seu aparelho fica alcançável pela internet enquanto o jogo está online. O jogo só responde pacotes selados nela. O encaminhamento é removido quando o jogo fecha, ou depois de uma hora se ele travar.
