#!/usr/bin/env python3
import os, re, sys
import xml.etree.ElementTree as ET
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "locales"))
from ar_tr import AR, TR
from ur_hi import UR, HI
from es_de import ES, DE
from fr_ru import FR, RU
from zh_ja import ZH, JA

ROOT = os.path.expanduser("~/workspace/mdauto")
LANGS = {"ar":("Arabic",AR),"tr":("Turkish",TR),"ur":("Urdu",UR),"hi":("Hindi",HI),
         "es":("Spanish",ES),"de":("German",DE),"fr":("French",FR),"ru":("Russian",RU),
         "zh":("Chinese (Simplified)",ZH),"ja":("Japanese",JA)}

base = ET.parse(os.path.join(ROOT,"res/values/strings.xml")).getroot()
keys = [s.get("name") for s in base]
en = [(s.text or "") for s in base]
SPEC = re.compile(r"%\d+\$[a-zA-Z]|%%|%[a-zA-Z]")

def esc(v):
    v = v.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
    if v != v.strip():  # preserve leading/trailing space by quoting whole string
        return '"' + v.replace("'","\\'") + '"'
    return v.replace("'","\\'").replace('"','\\"')

for code,(name,vals) in LANGS.items():
    assert len(vals) == len(keys), (code, len(vals), len(keys))
    for i,(k,e,v) in enumerate(zip(keys,en,vals)):
        assert sorted(SPEC.findall(e)) == sorted(SPEC.findall(v)), (code,i,k,e,v)
        assert v.strip(), (code,i,k)
        assert not v.startswith(("@","?")), (code,i,k,v)
    d = os.path.join(ROOT,f"res/values-{code}"); os.makedirs(d,exist_ok=True)
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             f'<!-- MDAuto own UI strings ({name}). Original translation of res/values/strings.xml, all {len(keys)} keys. -->',
             '<resources>']
    for k,v in zip(keys,vals):
        lines.append(f'    <string name="{k}">{esc(v)}</string>')
    lines.append('</resources>')
    p = os.path.join(d,"strings.xml")
    open(p,"w",encoding="utf-8").write("\n".join(lines)+"\n")
    # re-parse
    r = ET.parse(p).getroot()
    assert [s.get("name") for s in r] == keys, code
    print(code, name, len(vals), "keys", os.path.getsize(p), "bytes")
print("base keys", len(keys))
