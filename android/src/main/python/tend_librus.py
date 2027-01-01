"""Tend's door to librus-synergia: one account, one event loop, JSON in and out.

The library itself is used as published. Answers are {"ok": value} or {"error": kind, "status": n};
nothing from an exception's text leaves this file, because it could hold an address with a session.
"""

import asyncio
import dataclasses
import json
import threading
from datetime import date

from librus_synergia import Librus
from librus_synergia import exceptions as ex
from librus_synergia.client import LibrusSessionData
from librus_synergia.models import LibrusData

_loop = None
_librus = None


def _running():
    global _loop
    if _loop is None:
        _loop = asyncio.new_event_loop()
        threading.Thread(target=_loop.run_forever, name="librus", daemon=True).start()
    return _loop


def _is_id(name):
    return name == "id" or name.endswith("_id")


def _plain(value, name=""):
    """Dataclasses with their computed properties, dates as ISO text, every id as a string."""
    if dataclasses.is_dataclass(value):
        out = {f.name: _plain(getattr(value, f.name), f.name) for f in dataclasses.fields(value)}
        for key, member in vars(type(value)).items():
            if isinstance(member, property):
                out[key] = _plain(getattr(value, key), key)
        return out
    if isinstance(value, dict):
        # The id -> id and id -> name tables; a date as a key stays a date.
        ids = name == "lesson_subjects"
        return {k.isoformat() if isinstance(k, date) else str(k): str(v) if ids else _plain(v) for k, v in value.items()}
    if isinstance(value, (list, tuple, set, frozenset)):
        return [_plain(v) for v in value]
    if isinstance(value, date):
        return value.isoformat()
    if isinstance(value, bytes):
        raise TypeError("bytes do not go through JSON")
    return str(value) if _is_id(name) and value is not None else value


def _kind(err):
    if isinstance(err, ex.LibrusInvalidCredentialsError):
        return "credentials"
    if isinstance(err, ex.LibrusCaptchaRequiredError):
        return "captcha"
    if isinstance(err, ex.LibrusAuthError):
        return "session"
    if isinstance(err, ex.LibrusServerMaintenanceError):
        return "maintenance"
    if isinstance(err, ex.LibrusConnectionError):
        return "offline"
    if isinstance(err, ex.LibrusMessageSendError):
        return "sent_maybe" if getattr(err, "sent", None) is not False else "not_sent"
    return "unexpected"


def _answer(make, timeout, late="offline"):
    """Runs the coroutine `make()` gives on the library's loop and waits for it."""
    future = asyncio.run_coroutine_threadsafe(make(), _running())
    try:
        return json.dumps({"ok": _plain(future.result(timeout))}, ensure_ascii=False)
    except TimeoutError:
        future.cancel()
        return json.dumps({"error": late})
    except ex.LibrusError as err:
        return json.dumps({"error": _kind(err), "status": getattr(err, "status_code", None)})
    except Exception as err:
        return json.dumps({"error": "unexpected", "detail": type(err).__name__})


def open_account(login, password, session):
    """Takes over the account; talks to nobody yet. `session` is what `session()` gave before, or ""."""
    close_account()

    async def make():
        global _librus
        saved = LibrusSessionData(**json.loads(session)) if session else None
        _librus = Librus(login, password, session_data=saved, cache_reference_data=True)

    return _answer(make, 10)


def close_account():
    async def make():
        global _librus
        old, _librus = _librus, None
        if old is not None:
            await old.close()

    return _answer(make, 10)


def session():
    """The cookies to keep for next time; as secret as the password."""
    return "" if _librus is None else json.dumps(dataclasses.asdict(_librus.session_data))


async def _everything():
    data: LibrusData = await _librus.fetch_all()
    out = _plain(data)
    # Not part of a full read; neither is worth failing it.
    for key, ask in (("student_number", _librus.student_number), ("sent_messages", lambda: _librus.messages("outbox", limit=20))):
        try:
            out[key] = _plain(await ask())
        except ex.LibrusError:
            pass
    try:
        out["messages"] = _plain(await _librus.messages(limit=40)) or out["messages"]
    except ex.LibrusError:
        pass
    return out


def sign_in():
    return _answer(lambda: _librus.login(force=True), 60)


def everything():
    return _answer(_everything, 180)


def changes():
    return _answer(lambda: _librus.fetch_changes(), 90)


def week(day):
    return _answer(lambda: _librus.timetable(date.fromisoformat(day)), 60)


def letter(message_id, mailbox):
    return _answer(lambda: _librus.message(message_id, mailbox), 60)


def recipients():
    return _answer(lambda: _librus.message_recipients(), 60)


def send(account_id, topic, text):
    return _answer(lambda: _librus.send_message([account_id], topic, text), 90, late="sent_maybe")


def reply(message_id, text):
    return _answer(lambda: _librus.reply_to_message(message_id, text), 90, late="sent_maybe")


def read_notice(notice_id):
    return _answer(lambda: _librus.mark_announcement_read(notice_id), 60)


def attachment(file_id, message_id, folder):
    """Saves the file into `folder` and gives its name back. The name comes from outside, so only its last part counts."""
    import os

    async def make():
        file = await (_librus.download_attachment(file_id, message_id) if message_id else _librus.download_homework_attachment(file_id))
        name = os.path.basename(file.filename.replace("\\", "/")).lstrip(".") or "plik"
        with open(os.path.join(folder, name), "wb") as out:
            out.write(file.content)
        return {"name": name, "type": file.content_type}

    return _answer(make, 170)
