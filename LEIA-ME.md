# Espelho Painel (BYD Yuan Pro)

Ao abrir, o app captura a tela da central e a mostra no display do painel de
instrumentos, na área do meio (ajustável).

> ⚠️ **Segurança:** não use vídeo ou a tela da central no painel com o carro em
> movimento. Distrai o motorista e pode ser infração. Use parado, ou só com
> conteúdo estático (ex.: mapa). Você assume o uso por sua conta e risco.

> **Importante:** este código foi escrito sem poder compilar nem testar no carro.
> A parte que depende do carro é o painel aparecer como um display para o
> Android da central. O app mostra a lista de displays encontrados para isso.

## 1. Instalar o ADB no Windows

1. Baixe o "SDK Platform-Tools for Windows" (site oficial do Android, procure por *platform-tools*).
2. Extraia em `C:\platform-tools`.
3. Adicione ao PATH: Iniciar → "Editar as variáveis de ambiente do sistema" →
   Variáveis de Ambiente → `Path` → Novo → `C:\platform-tools`.
4. Abra um **novo** Prompt de Comando e teste: `adb version`.

## 2. Conectar ao carro por Wi-Fi (o que funciona no seu caso)

1. Notebook e carro precisam estar na **mesma rede** (por exemplo, o carro conectado ao hotspot do celular e o notebook também, ou o notebook no hotspot do carro, se ele tiver).
2. Descubra o **IP do carro** (nas configurações de Wi-Fi da central, nos detalhes da rede) e a **porta** da depuração (normalmente `5555`).
3. No Prompt de Comando, dentro desta pasta:
   ```
   conectar_wifi.bat 192.168.43.1
   ```
   (troque pelo IP real; para outra porta use `192.168.43.1:PORTA`). Isso equivale a `adb connect IP:5555` seguido de `adb devices`.
4. Resultado esperado: `IP:5555   device`.
   - `unauthorized` → toque em **Permitir** na tela da central.
   - `connection refused` / `timeout` → confira o IP, se a depuração por rede está ligada no carro e se os dois estão na mesma rede.
   - O IP do carro pode mudar quando ele reconecta ao Wi-Fi; se parar de conectar, confira o IP de novo.

Como você já usa o ADB por Wi-Fi, use o mesmo IP e a mesma porta que já funcionam para você.

(Via cabo USB: não funcionou no seu caso; costuma ser porta sem dados ou driver. Não é necessário.)

## 3. Gerar o APK

1. Instale o **Android Studio**.
2. `File → Open` e escolha esta pasta (`espelho-painel`). Aceite as atualizações de Gradle/plugin que ele sugerir e aguarde o *Sync*.
3. `Build → Build Bundle(s) / APK(s) → Build APK(s)`.
4. O arquivo fica em `app\build\outputs\apk\debug\app-debug.apk`.

## 4. Instalar e iniciar

Com o carro aparecendo em `adb devices`, rode no Prompt de Comando:
```
instalar_e_iniciar.bat 192.168.43.1
```
(com o IP real do carro). Ele conecta, instala, concede as permissões e abre o app.

Daí em diante basta abrir o app **Espelho Painel** na central: ele começa a espelhar sozinho.

## 5. Ajustes

- No app: escolha o display do painel na lista e use os controles deslizantes para posição/tamanho (em % do painel).
- Pelo notebook: `ajustar_area.bat 2 20 15 60 70`
  (display_id, x, y, largura, altura em %).
- Logs: `adb logcat -s EspelhoPainel`.
- Diagnóstico completo: `python diagnostico_painel.py` e envie o `relatorio_painel.txt`.

## Se o painel não mostrar nada

- A lista do app só mostra "Display 0": o Android da central não expõe o painel a apps comuns. Envie o `relatorio_painel.txt` para analisarmos outro caminho.
- Aparece outro display mas dá erro: veja `adb logcat -s EspelhoPainel` e me mande a mensagem.
