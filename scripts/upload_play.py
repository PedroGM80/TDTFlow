#!/usr/bin/env python3
"""Sube un AAB a una pista de Google Play sin tocar una revisión en curso.

Al confirmar una edición, Google cancela por defecto la revisión pendiente y la vuelve a
empezar. Aquí se pide ERROR_IF_IN_REVIEW: si hay cambios en revisión no se publica nada y
el trabajo falla, listo para relanzarlo cuando Google termine.

Uso: PLAY_JSON='<cuenta de servicio>' upload_play.py <paquete> <pista> <archivo.aab>
"""
import json
import os
import sys

from google.oauth2 import service_account
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError
from googleapiclient.http import MediaFileUpload

SCOPE = "https://www.googleapis.com/auth/androidpublisher"


def upload(service, package: str, track: str, aab: str) -> int:
    """Sube el AAB, lo asigna a la pista y confirma. Devuelve el versionCode."""
    edits = service.edits()
    edit_id = edits.insert(packageName=package, body={}).execute()["id"]
    target = {"packageName": package, "editId": edit_id}

    media = MediaFileUpload(aab, mimetype="application/octet-stream", resumable=True)
    version = edits.bundles().upload(**target, media_body=media).execute()["versionCode"]
    release = {"status": "completed", "versionCodes": [str(version)]}
    edits.tracks().update(**target, track=track, body={"releases": [release]}).execute()
    edits.commit(**target, changesInReviewBehavior="ERROR_IF_IN_REVIEW").execute()
    return version


def main() -> int:
    package, track, aab = sys.argv[1:4]
    credentials = service_account.Credentials.from_service_account_info(
        json.loads(os.environ["PLAY_JSON"]), scopes=[SCOPE]
    )
    service = build("androidpublisher", "v3", credentials=credentials, cache_discovery=False)
    try:
        version = upload(service, package, track, aab)
    except HttpError as error:
        reason = error.reason or str(error)
        if "in review" in reason.lower():
            print("::error::Google está revisando otra versión: no se ha subido nada. "
                  "Relanza este trabajo cuando termine.")
        else:
            print(f"::error::Google Play ha rechazado la subida: {reason}")
        return 1
    print(f"Versión {version} publicada en la pista {track}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
