#!/usr/bin/env bash
# Creates the local build files that git does not hold. Existing files stay as they are.
set -euo pipefail

if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storetype PKCS12 \
    -storepass android -keypass android -alias androiddebugkey \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
fi

# Fake values: enough to compile and to run the emulator tests, not enough to sign in.
# The API key has the real format because the Firebase SDK rejects other formats at run time.
if [ ! -f app/google-services.json ]; then
  cat > app/google-services.json <<JSON
{
  "project_info": {
    "project_number": "000000000000",
    "project_id": "demo-no-project",
    "storage_bucket": "demo-no-project.appspot.com"
  },
  "client": [
    {
      "client_info": {
        "mobilesdk_app_id": "1:000000000000:android:0000000000000000000000",
        "android_client_info": { "package_name": "com.aistudio.salarysaathi.kmpvqr" }
      },
      "oauth_client": [
        { "client_id": "000000000000-fake.apps.googleusercontent.com", "client_type": 3 }
      ],
      "api_key": [{ "current_key": "$(printf 'AIza%035d' 0)" }],
      "services": { "appinvite_service": { "other_platform_oauth_client": [] } }
    }
  ],
  "configuration_version": "1"
}
JSON
fi
