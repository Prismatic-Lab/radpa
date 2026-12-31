import json,urllib.request,urllib.parse,sys,os
UA={"User-Agent":"RadpaResearch/0.3 (hiking app data check; contact radpa@example.com)"}
def wikitext(lang,title):
    u=f"https://{lang}.wikipedia.org/w/api.php?"+urllib.parse.urlencode({"action":"query","titles":title,"prop":"revisions","rvprop":"content|timestamp","rvslots":"main","redirects":1,"format":"json","formatversion":2})
    d=json.load(urllib.request.urlopen(urllib.request.Request(u,headers=UA),timeout=30))
    p=d["query"]["pages"][0]
    if "missing" in p: return None,None
    r=p["revisions"][0]; return r["slots"]["main"]["content"], r["timestamp"]
os.makedirs("wt",exist_ok=True)
for arg in sys.argv[1:]:
    lang,title=arg.split(":",1)
    t,ts=wikitext(lang,title)
    fn="wt/"+lang+"_"+title.replace("/","_").replace(" ","_")+".txt"
    if t: open(fn,"w").write(t)
    print(lang,title,ts,len(t) if t else "MISSING")
