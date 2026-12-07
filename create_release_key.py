"""Generate the owner's signing key locally, OUTSIDE the project. Python stdlib only."""
from pathlib import Path
import base64
import shutil
import subprocess
import sys
import os

keytool = shutil.which('keytool')
if not keytool and os.environ.get('JAVA_HOME'):
    candidate = Path(os.environ['JAVA_HOME']) / 'bin' / ('keytool.exe' if os.name == 'nt' else 'keytool')
    if candidate.is_file(): keytool = str(candidate)
if not keytool:
    sys.exit('keytool non trovato. Installa un JDK (es. Temurin 17), configura JAVA_HOME o PATH e riprova.')
folder = Path.home() / 'NightStack-signing-private'
folder.mkdir(mode=0o700, exist_ok=True)
key = folder / 'nightstack.p12'
encoded = folder / 'NIGHTSTACK_KEYSTORE_BASE64.txt'
if not key.exists():
    print('Scegli una password robusta (almeno 6 caratteri) e conservala. Non verrà memorizzata dallo script.', flush=True)
    subprocess.run([keytool, '-genkeypair', '-storetype', 'PKCS12', '-keystore', str(key), '-alias', 'nightstack', '-keyalg', 'RSA', '-keysize', '3072', '-validity', '10000', '-dname', 'CN=NightStack Release'], check=True)
else:
    print('Chiave esistente conservata; non sarà rigenerata.')
encoded.write_text(base64.b64encode(key.read_bytes()).decode('ascii'), encoding='ascii')
if os.name != 'nt':
    key.chmod(0o600); encoded.chmod(0o600)
print(f'Chiave privata: {key}\nBase64: {encoded}\n')
print('GitHub > Settings > Secrets and variables > Actions > New repository secret')
print('NIGHTSTACK_KEYSTORE_BASE64 = intero contenuto del file Base64')
print('NIGHTSTACK_KEYSTORE_PASSWORD = password scelta per il keystore')
print('Conserva il file .p12 e la password in un backup sicuro. Non caricare nessuno di questi file nel repository.')
