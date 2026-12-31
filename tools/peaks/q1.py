import json,urllib.request,urllib.parse,sys
UA={"User-Agent":"RadpaResearch/0.3 (hiking app data check; contact radpa@example.com)"}
def get(url):
    return json.load(urllib.request.urlopen(urllib.request.Request(url,headers=UA),timeout=30))
titles=sys.argv[1].split("|")
u="https://en.wikipedia.org/w/api.php?"+urllib.parse.urlencode({"action":"query","titles":"|".join(titles),"prop":"coordinates|pageprops","redirects":1,"format":"json"})
d=get(u)
for p in d["query"]["pages"].values():
    print(p.get("title"),p.get("coordinates",[{}])[0].get("lat"),p.get("coordinates",[{}])[0].get("lon"),p.get("pageprops",{}).get("wikibase_item"),"MISSING" if "missing" in p else "")
