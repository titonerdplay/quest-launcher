# Meu Launcher (Quest 3S)

Launcher com a sua ordem e suas categorias, em um painel 2D. **Etapa 1.**

## Instalar
1. No navegador do Quest, abra
   https://github.com/titonerdplay/quest-launcher/releases/latest/download/QuestLauncher.apk
2. Abra o arquivo baixado pelo gerenciador de arquivos e instale.
3. O app aparece na biblioteca, em Fontes desconhecidas, como **Meu Launcher**.

Para atualizar, instale por cima. **Não desinstale**, ou a organização se perde.

## O que faz
- Lista apps da loja e de Fontes desconhecidas.
- Categorias (começa com Jogos e Entretenimento), favoritos, renomear, esconder, busca.
- **Organizar:** toque no app e depois no lugar de destino.
- Ordem: Minha ordem, A–Z ou Recentes. App novo entra no fim, marcado como NOVO.
- **⋮** (ou segurar) abre o menu do app.

## Jogos, ícones e PC
- Jogos e entretenimento são separados por palpite (o que o app declara, se é de VR e uma
  lista de nomes conhecidos). Só acontece uma vez por app; a sua escolha vale depois.
- App sem ícone ganha uma letra colorida. **⋮ > Trocar ícone** ou pelo PC.

## Computador
Baixe o [MeuQuest.exe](https://github.com/titonerdplay/quest-launcher/releases/latest/download/MeuQuest.exe)
(Windows). Ele procura o Quest por cabo e por Wi-Fi. Na primeira vez, toque em **Permitir** no
launcher do Quest. A tela é um espelho do launcher: clique abre o app no Quest, botão direito
abre o menu, arrastar muda a ordem, soltar uma imagem num app troca o ícone.

A conexão fica em segundo plano (desligue em **Computador**) enquanto o Quest estiver acordado.
Só computadores permitidos acessam, mas qualquer um na rede pode *pedir* acesso, e a conexão
não é criptografada: use só na sua rede.

## Arquivos e APK
**Arquivos** no launcher e no PC: copiar, mover, renomear, apagar, instalar APK. Não há lixeira.
Android/data não aparece. Se o Quest não mostrar a tela de permissão, ligue o cabo e use
**Liberar permissões** no programa do PC.

## Fechar apps (precisa da Depuração sem fio)
Tudo no próprio Quest, em **Opções > Conexão para fechar apps**. Depois de reiniciar o
Quest é preciso ligar a Depuração sem fio de novo.

Plano B, se os menus não aparecerem: no PC, `adb tcpip 5555` (também se perde ao reiniciar).

Apps de sistema não são fechados (menos o navegador e o TV).

## Ainda não testado em um Quest
Já confirmado: o app abre e abre jogos. Falta testar: pareamento, fechar apps, seletor de ícone,
permissão de arquivos, instalação de APK, conexão com o PC e o programa do Windows, o segundo plano.

## Ainda não existe
Otimizador (Etapa 2) e acesso rápido pela dock (Etapa 3).

## Chave de assinatura
`signing/quest.p12` está no repositório público para as atualizações instalarem por cima.
Qualquer pessoa pode assinar um APK com ela: instale só o que vier deste repositório.

## Créditos
libadb-android e sun-security-android (Muntashir Al-Islam, usadas sob Apache-2.0 / licenças
próprias), Conscrypt (Apache-2.0). O Lightning Launcher (GPL-3.0) foi consultado como
referência; nenhum código dele foi copiado.
