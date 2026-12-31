import json,urllib.request,urllib.parse,sys
UA={"User-Agent":"RadpaResearch/0.3 (hiking app data check; contact radpa@example.com)"}
def get(url):
    return json.load(urllib.request.urlopen(urllib.request.Request(url,headers=UA),timeout=30))
def search(term,lang):
    u="https://www.wikidata.org/w/api.php?"+urllib.parse.urlencode({"action":"wbsearchentities","search":term,"language":lang,"uselang":"en","limit":6,"format":"json"})
    return [(r["id"],r.get("label"),r.get("description","")) for r in get(u)["search"]]
def ents(ids):
    out={}
    for i in range(0,len(ids),40):
        u="https://www.wikidata.org/w/api.php?"+urllib.parse.urlencode({"action":"wbgetentities","ids":"|".join(ids[i:i+40]),"props":"labels|claims|sitelinks|descriptions","languages":"en|fa","format":"json"})
        out.update(get(u)["entities"])
    return out
def summ(e):
    c=e.get("claims",{})
    def v(p):
        return [x["mainsnak"].get("datavalue",{}).get("value") for x in c.get(p,[])]
    co=v("P625"); el=v("P2044"); adm=v("P131"); inst=v("P31")
    els=[(x["amount"],x.get("unit","").split("/")[-1]) for x in el if x]
    cos=[(x["latitude"],x["longitude"]) for x in co if x]
    return dict(id=e["id"],en=e.get("labels",{}).get("en",{}).get("value"),fa=e.get("labels",{}).get("fa",{}).get("value"),
        desc=e.get("descriptions",{}).get("en",{}).get("value"),coords=cos,ele=els,adm=[x["id"] for x in adm if x],inst=[x["id"] for x in inst if x],
        enwiki=e.get("sitelinks",{}).get("enwiki",{}).get("title"),fawiki=e.get("sitelinks",{}).get("fawiki",{}).get("title"))
if __name__=="__main__":
    mode=sys.argv[1]
    if mode=="s":
        for t in sys.argv[2:]:
            lang="fa" if any('\u0600'<=ch<='\u06ff' for ch in t) else "en"
            print("##",t, search(t,lang))
    else:
        es=ents(sys.argv[2:])
        for k in sys.argv[2:]:
            print(json.dumps(summ(es[k]),ensure_ascii=False))
