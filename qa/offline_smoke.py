"""Run against a fresh RecallOffline26 test AVD, with the release APK installed."""
import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

adb = Path(os.environ["ANDROID_HOME"]) / "platform-tools/adb.exe"
serial = "emulator-5574"


def shell(*args):
    return subprocess.check_output([adb, "-s", serial, "shell", *map(str, args)],
                                   timeout=120).decode("utf-8", errors="replace").strip()


def launch():
    shell("am", "start", "-W", "-n", "study.recall/.MainActivity")


def screen():
    shell("uiautomator", "dump", "/data/local/tmp/recall-ui.xml")
    return list(ET.fromstring(shell("cat", "/data/local/tmp/recall-ui.xml")).iter("node"))


def tap_node(node):
    x1,y1,x2,y2 = map(int,re.findall(r"\d+",node.attrib["bounds"]))
    shell("input","tap",(x1+x2)//2,(y1+y2)//2)


def find(label, click=False, prefix=False):
    last = []
    for try_no in range(8):
        last = [n for n in screen() if n.get("text")]
        for node in last:
            s = node.get("text")
            if (s.startswith(label) if prefix else s == label):
                if click:
                    tap_node(node)
                return node
        if try_no > 0:
            shell("input","swipe",260,770,260,350,300)
        time.sleep(0.5)
    raise AssertionError(f"{label}: {[n.get('text') for n in last]}")


def tap(label, prefix=False):
    return find(label, True, prefix)


def main():
    assert shell("getprop","ro.kernel.qemu") == "1"
    shell("svc","wifi","disable")
    shell("svc","data","disable")
    shell("settings","put","global","airplane_mode_on","1")
    shell("am","broadcast","-a","android.intent.action.AIRPLANE_MODE","--ez","state","true")
    assert shell("settings","get","global","airplane_mode_on") == "1"
    shell("wm","size","540x960")
    shell("wm","density","200")
    launch()
    find("12")
    tap("Карточки")
    tap("Добавить")
    tap("Одну карточку")
    for label, value in [("Вопрос или слово","offline-check"),("Ответ","offline-answer")]:
        tap(label)
        shell("input","text",value)
        shell("input","keyevent","4")
    tap("Сохранить")
    tap("Сегодня")
    find("13")
    tap("Начать повторение")
    for index in range(13):
        if index == 12:
            find("offline-check")
        tap("Коснитесь карточки, чтобы увидеть ответ")
        tap("Хорошо",prefix=True)
    find("Повторено: 13")
    tap("На сегодня")
    tap("Тесты")
    tap("Настройки теста")
    tap("Самопроверка")
    tap("Начать тест",prefix=True)
    for i in range(5):
        tap("Показать ответ")
        tap("Ошибся" if i == 0 else "Ответил правильно")
    find("Верно: 4 из 5")
    tap("Новый тест")
    tap("Прогресс")
    find("80%")
    shell("am","force-stop","study.recall")
    launch()
    find("0")
    tap("Прогресс")
    find("80%")
    find("13")
    print("PASS: offline first launch, add card, 13 reviews, 5 quiz answers, progress and persistence", flush=True)


if __name__ == "__main__":
    main()

