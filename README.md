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
- **Conectar ao PC:** abra no navegador do PC o endereço mostrado e digite o PIN. Mesma rede,
  não precisa de internet. Configura o launcher e passa arquivos (é preciso permitir o acesso
  aos arquivos uma vez). Conexão sem criptografia: use só na sua rede. Deixe o launcher aberto.
  A pasta Android/data não aparece.

## Fechar apps (precisa da Depuração sem fio)
Tudo no próprio Quest, em **Opções > Conexão para fechar apps**. Depois de reiniciar o
Quest é preciso ligar a Depuração sem fio de novo.

Plano B, se os menus não aparecerem: no PC, `adb tcpip 5555` (também se perde ao reiniciar).

Apps de sistema não são fechados (menos o navegador e o TV).

## Ainda não testado em um Quest
Já confirmado: o app abre e abre jogos. Falta testar: pareamento, fechar apps, seletor de ícone
no headset, permissão de arquivos e a conexão com o PC.

## Ainda não existe
Otimizador (Etapa 2) e acesso rápido pela dock (Etapa 3).

## Chave de assinatura
`signing/quest.p12` está no repositório público para as atualizações instalarem por cima.
Qualquer pessoa pode assinar um APK com ela: instale só o que vier deste repositório.

## Créditos
libadb-android e sun-security-android (Muntashir Al-Islam, usadas sob Apache-2.0 / licenças
próprias), Conscrypt (Apache-2.0). O Lightning Launcher (GPL-3.0) foi consultado como
referência; nenhum código dele foi copiado.
