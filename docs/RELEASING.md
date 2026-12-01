# Como publicar uma nova versão

**Todo push na `master` (ou `main`) publica uma versão.** O workflow **Build APK** (`.github/workflows/build.yml`) compila o APK assinado e substitui a release `latest` do GitHub. A release contém:

- `QuickRevive.apk`: o APK assinado com a chave do projeto;
- `latest.json`: os metadados lidos pelo atualizador do app, incluindo o SHA-256 do APK.

O workflow não roda os testes, para ser mais rápido. Se o código não compilar, nada é publicado. Ao mexer no parser ou no detector de apagadas (`capture/`, `domain/`), rode os testes antes de subir: `./gradlew testDebugUnitTest`.

## Configuração única

### 1. Repositório

O repositório precisa se chamar exatamente **`MatheusTogni/QuickRevive`**. Esse nome está em `app/build.gradle.kts` (`UPDATE_REPO`), e o atualizador recusa APK de qualquer outro endereço. Se mudar o nome, mude também esse campo.

### 2. Chave de assinatura

Gere a chave **uma única vez**, guarde o arquivo e a senha num lugar seguro (com backup) e **nunca** coloque no repositório. Precisa do `keytool`, que vem com qualquer JDK 17:

```bash
keytool -genkeypair -v -storetype PKCS12 -keystore quickrevive-release.p12 \
  -alias quickrevive -keyalg RSA -keysize 4096 -validity 36500 \
  -dname "CN=Quick Revive"
```

Para gerar o base64 do arquivo:

- Git Bash: `base64 -w0 quickrevive-release.p12 > chave.b64.txt`
- PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("quickrevive-release.p12")) | Out-File chave.b64.txt`

### 3. GitHub Secrets

Cadastre em **Settings › Secrets and variables › Actions › New repository secret**:

| Secret | Valor |
|---|---|
| `QR_KEYSTORE_BASE64` | conteúdo de `chave.b64.txt`, numa linha só |
| `QR_KEYSTORE_PASSWORD` | senha do keystore |
| `QR_KEY_ALIAS` | `quickrevive` (ou o alias que você usou) |
| `QR_KEY_PASSWORD` | senha da chave (no PKCS12 é igual à do keystore) |

Depois, apague o `chave.b64.txt`.

Sem esses secrets, o APK sai assinado com a chave de debug do runner. Esse APK funciona, mas **não instala por cima** de uma versão assinada com a chave oficial.

Para assinar localmente com a chave oficial, defina as variáveis de ambiente (ou coloque as entradas em `~/.gradle/gradle.properties`, **fora** do projeto):
```
QR_KEYSTORE_PATH=C:/caminho/quickrevive-release.p12
QR_KEYSTORE_PASSWORD=...
QR_KEY_ALIAS=quickrevive
QR_KEY_PASSWORD=...
```

## Esquema de versões

A versão vem do número do run do workflow (`N`): `versionName` = `1.0.N` e `versionCode` = `10000 + N`. Como o número só cresce, cada push gera uma versão maior que a anterior.

As notas da versão exibidas no app são a mensagem do commit. Para publicar de novo sem mudar código, use **Actions › Build APK › Run workflow**.

## Cuidados

- **Nunca perca nem troque a chave e nunca mude o `applicationId`.** Sem a mesma chave, o Android recusa a atualização, e o usuário teria que desinstalar o app e perder as mensagens guardadas.
- Mudança no banco Room exige subir a versão do `AppDatabase` e escrever uma `Migration`.
- Todo push na `master` vira release. Trabalho incompleto vai em outra branch.
