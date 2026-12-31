# Builds assets/peaks/iran_peaks.json from curated, sourced data. Run: python3 build_peaks.py
# Policy: summit coords = OSM natural=peak/volcano node (looked up via Nominatim 2026-12-17) cross-checked with Wikipedia/Wikidata
# coords; elevation = value at least two sources agree on (±15 m) else median with range. Routes/shelters only from cited text.
import json, math, urllib.parse
CHECKED = "2026-12-17"
W = lambda lang, t: f"https://{lang}.wikipedia.org/wiki/" + urllib.parse.quote(t.replace(' ', '_'))
O = lambda n: "https://www.openstreetmap.org/" + n
def dist(a, b, c, d):
    R = 6371000; p1, p2 = math.radians(a), math.radians(c); dp = p2 - p1; dl = math.radians(d - b)
    h = math.sin(dp/2)**2 + math.cos(p1)*math.cos(p2)*math.sin(dl/2)**2
    return 2*R*math.asin(math.sqrt(h))
def dms(d, m=0, s=0): return d + m/60 + s/3600
DAM = "https://damavandmt.blogspot.com/2024/08/Damavand-camps.html"
# fields: key, fa, en, province, range, osm(node,lat,lon,ele) or None, wiki(lat,lon) or None, eles{src:val}, ele(chosen), sources, routes, shelters, season, hazards, notes
P = []
def peak(**k): P.append(k)
peak(key="damavand", fa="دماوند", en="Mount Damavand", prov="مازندران", range="البرز مرکزی",
     osm=("node/25944923", 35.9543650, 52.1103419, 5609), wiki=(35.955278, 52.109167),
     eles={"en.wikipedia": 5610, "OSM": 5609, "fa.wikipedia": 5671}, ele=5610,
     src=[W("en", "Mount Damavand"), W("fa", "دماوند"), DAM],
     routes=[
        dict(name="جبههٔ جنوبی (رایج‌ترین)", start="دوراهی جادهٔ پلور–رینه ← مسجد ← گوسفندسرا", grade="آسان‌ترین جبهه؛ پاکوب واضح، بدون درگیری با سنگ (فنی نیست اما ارتفاع بسیار زیاد)", src=W("fa", "دماوند")),
        dict(name="جبههٔ شمالی", start="روستای ناندل", grade="سخت‌ترین جبهه؛ بین یخچال‌های سیوله و دوبی‌سل", src=W("fa", "دماوند")),
        dict(name="جبههٔ شمال‌شرقی", start="روستای حاجی‌دلا ← گوسفندسرا ← دشت چمن", grade="طولانی‌ترین مسیر؛ معمولاً دو روزه با شب‌مانی در تخت فریدون", src=W("fa", "دماوند")),
        dict(name="جبههٔ غربی", start="پارکینگ ~۳۴۰۰ متر", up="حدود ۳ ساعت تا پناهگاه سیمرغ", grade="شیب انتهای مسیر نسبتاً زیاد", src=W("fa", "دماوند"))],
     shelters=[
        dict(name="کمپ روستای پلور", ele=2270, lat=35.8465, lon=52.0605, src=DAM),
        dict(name="مسجد صاحب‌الزمان (یال جنوبی)", ele=3000, src=W("fa", "دماوند")),
        dict(name="پناهگاه گوسفندسرا", ele=3025, lat=35.9020, lon=52.1094, src=DAM),
        dict(name="جان‌پناه بارگاه سوم (قدیم)", ele=4210, lat=35.9305, lon=52.1085, src=DAM, note="ویکی‌پدیای فارسی: ۴۲۰۰ م"),
        dict(name="پناهگاه بارگاه سوم (جدید)", ele=4245, lat=35.9316, lon=52.1093, src=DAM, note="OSM: ۴۲۴۰ م؛ ویکی‌پدیای انگلیسی: ۴۲۲۰ م"),
        dict(name="پناهگاه سیمرغ (جبههٔ غربی)", ele=4200, lat=35.9564, lon=52.0825, src=DAM, note="آب دارد (ویکی‌پدیای فارسی)"),
        dict(name="جان‌پناه تخت فریدون (شمال‌شرقی)", ele=4380, lat=35.9665, lon=52.1341, src=DAM),
        dict(name="جان‌پناه ۴۰۰۰ (شمالی)", ele=3996, lat=35.9782, lon=52.1112, src=DAM),
        dict(name="جان‌پناه ۵۰۰۰ (شمالی)", ele=4624, lat=35.9681, lon=52.1147, src=DAM, note="با نام «۵۰۰۰» شناخته می‌شود ولی حدود ۴۶۰۰ متر است")],
     hazards="باد شدید (گاهی بیش از ۱۵۰ کیلومتر بر ساعت در ارتفاعات)، سرما، ارتفاع‌زدگی؛ همهٔ جبهه‌ها در ارتفاع بالای ۴۰۰۰ متر هستند.",
     notes="ارتفاع در منابع متفاوت است: ۵۶۰۹–۵۶۱۰ (OSM، ویکی‌پدیای انگلیسی) و ۵۶۷۱ متر (عدد قدیمی رایج، ویکی‌پدیای فارسی).")
peak(key="alamkuh", fa="علم‌کوه", en="Alam-Kuh", prov="مازندران", range="البرز مرکزی (تخت سلیمان)",
     osm=("node/692947979", 36.3752238, 50.9610108, 4826), wiki=(dms(36,22,32.65), dms(50,57,41.31)),
     eles={"OSM (سازمان نقشه‌برداری)": 4826, "en.wikipedia متن": 4828, "en.wikipedia جعبه": 4850}, ele=4826,
     src=[W("en", "Alam-Kuh"), W("fa", "علم‌کوه"), O("node/692947979")],
     routes=[
        dict(name="جبههٔ جنوبی", start="رودبارک ← ونداربن ← تنگ گلو ← حصارچال", grade="ساده‌ترین مسیر؛ معمولاً با شب‌مانی در دشت حصارچال", src=W("fa", "علم‌کوه")),
        dict(name="جبههٔ شمالی (گردنهٔ سیاه‌سنگ)", start="رودبارک ← ونداربن ← پناهگاه سرچال ← علم‌چال", grade="از سخت‌ترین مسیرهای کوهپیمایی ایران؛ معمولاً با شب‌مانی در سرچال", src=W("fa", "علم‌کوه")),
        dict(name="گردهٔ آلمان‌ها", start="رودبارک ← سرچال ← علم‌چال", grade="کوتاه‌تر ولی نیازمند ابزار فنی", src=W("fa", "علم‌کوه")),
        dict(name="دیوارهٔ شمالی", start="رودبارک ← سرچال ← علم‌چال", grade="دیواره‌نوردی فنی (دیوارهٔ گرانیتی ۵۵۰–۸۰۰ متری)", src=W("fa", "علم‌کوه"))],
     shelters=[dict(name="پناهگاه سرچال", src=W("fa", "علم‌کوه")), dict(name="دشت حصارچال (محل کمپ)", src=W("fa", "علم‌کوه"))],
     hazards="ریزش سنگ (پس از زلزلهٔ ۲۰۰۴ کابل‌ها آسیب دید و منطقه چند ماه بسته شد)، یخچال و برف دائمی.",
     notes="ارتفاع در منابع ۴۸۲۶ تا ۴۸۵۰ متر ذکر شده است.")
peak(key="sabalan", fa="سبلان", en="Sabalan", prov="اردبیل", range="آذربایجان (آتشفشانی)",
     osm=("node/3278082076", 38.2671583, 47.8369321, 4811), wiki=(dms(38,16,1), dms(47,50,13)),
     eles={"en.wikipedia": 4811, "fa.wikipedia": 4811, "OSM": 4811}, ele=4811,
     src=[W("en", "Sabalan"), W("fa", "سبلان"), O("node/3278082076")],
     routes=[
        dict(name="شمال‌شرقی (رایج)", start="آبگرم شابیل (جنوب لاهرود، جادهٔ اردبیل–مشگین‌شهر) ← پناهگاه ← یال شرقی", up="از پناهگاه: صبح تا ظهر (چند ساعت)", grade="ساده؛ پاکوب و پرچم‌های راهنما (اسکرمبل درجهٔ ۲)", src=W("fa", "سبلان")),
        dict(name="غربی", start="دریاچهٔ قره‌گل ← هره‌چال ← یخچال هره ← جان‌پناه غربی", src=W("fa", "سبلان")),
        dict(name="جنوبی", start="جنوب قله، پایان روی یال شرقی", grade="سخت‌ترین مسیر؛ تخته‌سنگ‌های بزرگ، بدون جان‌پناه", src=W("fa", "سبلان"))],
     shelters=[dict(name="پناهگاه سبلان (یال شرقی)", ele=3600, src=W("en", "Sabalan"))],
     season="اواخر خرداد تا اواخر مرداد (late June – mid August)",
     hazards="سرمای شدید و برف در زمستان؛ گزارش‌های گم‌شدن کوهنوردان در زمستان (هلال احمر اردبیل).",
     notes="یک تا دو روز هم‌هوایی در اردبیل یا تهران توصیه شده است. دریاچهٔ قله جز حدود چهار هفته در تابستان یخ‌زده است.")
peak(key="takht", fa="تخت سلیمان", en="Mount Takht-e Suleyman", prov="مازندران", range="البرز مرکزی (تخت سلیمان)",
     osm=("node/6673877715", 36.3906498, 50.9592302, 4665), wiki=(dms(36,23,27), dms(50,57,37)),
     eles={"en.wikipedia": 4659, "OSM": 4665}, ele=4659,
     src=[W("en", "Mount Takht-e Suleyman"), O("node/6673877715")], routes=[], shelters=[])
peak(key="dena", fa="دنا (قاش‌مستان)", en="Dena", prov="کهگیلویه و بویراحمد", range="زاگرس",
     osm=("node/860876538", 30.9511762, 51.4359184, 4413), wiki=(dms(30,57), dms(51,26)),
     eles={"en.wikipedia": 4409, "OSM": 4413, "fa.wikipedia (قاش مستان)": 4459}, ele=4409,
     src=[W("en", "Dena"), W("fa", "دنا"), O("node/860876538")], routes=[], shelters=[],
     notes="رشته‌کوهی حدود ۹۰ کیلومتری با ده‌ها قلهٔ بالای ۴۰۰۰ متر؛ ویکی‌پدیای فارسی بلندترین قله (قاش مستان/بیژن ۳) را ۴۴۵۹ متر نوشته است.")
peak(key="kholeno", fa="خلنو", en="Kholeno", prov="تهران", range="البرز مرکزی",
     osm=("node/3337995119", 36.0647010, 51.5517691, 4369), wiki=(dms(36,3,53), dms(51,33,7)),
     eles={"en.wikipedia": 4375, "fa.wikipedia": 4375, "OSM": 4369}, ele=4375,
     src=[W("en", "Kholeno"), W("fa", "خلنو"), O("node/3337995119")],
     routes=[
        dict(name="جبههٔ جنوبی (رایج)", start="تنگه‌ای در شمال روستای لالان", src=W("fa", "خلنو")),
        dict(name="از سرکچال و گردنهٔ ورزا", start="شمشک", src=W("fa", "خلنو"))],
     shelters=[], hazards="مسیر جنوبی در زمستان در معرض بهمن است.", notes="بلندترین نقطهٔ استان تهران.")
peak(key="azadkuh", fa="آزادکوه", en="Azad Kuh", prov="مازندران", range="البرز مرکزی",
     osm=("node/3094920558", 36.1692576, 51.5028340, 4366), wiki=(dms(36,10), dms(51,30)),
     eles={"en.wikipedia": 4355, "fa.wikipedia": 4355, "OSM": 4366}, ele=4355,
     src=[W("en", "Azad Kooh"), W("fa", "آزادکوه"), O("node/3094920558")],
     routes=[
        dict(name="شمال‌شرق (رایج و نزدیک‌ترین)", start="روستای کلاک بالا ← گردنهٔ چورن", up="در تابستان ۱ تا ۲ روز", grade="در تابستان بدون نیاز به وسایل فنی", src=W("fa", "آزادکوه")),
        dict(name="جنوب‌غرب (طولانی‌ترین)", start="روستای وارنگه‌رود ← درهٔ شیرکمر ← دشت سوتک ← گردنهٔ چورن", src=W("fa", "آزادکوه")),
        dict(name="شمالی", start="روستای نسن ← دشت کمانکوه ← گردنهٔ چورن", up="حدود ۲ روز", src=W("fa", "آزادکوه"))],
     shelters=[], hazards="هیچ پناهگاهی در مسیرها نیست (چادر لازم است)؛ خطر بهمن در زمستان.")
peak(key="hezar", fa="هزار", en="Kuh-e Hezar", prov="کرمان", range="کوهستان‌های مرکزی ایران",
     osm=("node/5800665182", 29.5117200, 57.2710830, 4501), wiki=(dms(29,30,42), dms(57,16,18)),
     eles={"en.wikipedia": 4500, "fa.wikipedia": 4501, "OSM": 4501}, ele=4501,
     src=[W("en", "Hazaran"), W("fa", "کوه هزار"), O("node/5800665182")], routes=[], shelters=[],
     notes="روستای باب‌زنگی (۳۳۰۹ متر) روی این کوهستان مرتفع‌ترین سکونتگاه ایران ذکر شده است.")
peak(key="zardkuh", fa="زردکوه", en="Zard-Kuh", prov="چهارمحال و بختیاری", range="زاگرس",
     osm=("node/1895577280", 32.3645807, 50.0773489, 4213), wiki=(dms(32,21,52), dms(50,4,39)),
     eles={"en.wikipedia": 4221, "fa.wikipedia": 4221, "OSM": 4213}, ele=4221,
     src=[W("en", "Zard-Kuh"), W("fa", "زردکوه"), O("node/1895577280")], routes=[], shelters=[],
     notes="منابع در ارتفاع زردکوه اختلاف زیادی دارند (یادداشت ویکی‌پدیا).")
peak(key="shahalborz", fa="شاه‌البرز", en="Shah Alborz", prov="البرز / قزوین", range="البرز مرکزی",
     osm=("node/6665992020", 36.3144281, 50.7529110, 4139), wiki=(dms(36,18,53), dms(50,45,9)),
     eles={"en.wikipedia": 4200, "fa.wikipedia": 4170, "OSM": 4139}, ele=4170,
     src=[W("en", "Shah Alborz"), W("fa", "شاه البرز"), O("node/6665992020")],
     routes=[
        dict(name="یال جنوبی (رایج)", start="طالقان، روستای حسنجون", grade="«پیاده‌روی» (walk-up)", src=W("en", "Shah Alborz")),
        dict(name="دهلیز شمالی", start="الموت، گرمارود", src=W("fa", "شاه البرز")),
        dict(name="سی‌چشمه", start="طالقان، روستای هرنج", src=W("fa", "شاه البرز"))],
     shelters=[], season="اسفند تا شهریور (March–September، به نقل ویکی‌پدیای انگلیسی)",
     notes="ارتفاع در منابع ۴۱۳۹ تا ۴۲۰۰ متر.")
peak(key="sialan", fa="سیالان", en="Sialan", prov="مازندران / قزوین", range="البرز مرکزی",
     osm=("node/3208151124", 36.5117232, 50.6986093, 4176), wiki=(dms(36,30,42.6), dms(50,41,55.2)),
     eles={"en.wikipedia": 4250, "fa.wikipedia": 4250, "OSM": 4176}, ele=4250,
     src=[W("en", "Sialan"), W("fa", "سیالان"), O("node/3208151124")],
     routes=[
        dict(name="جنوبی", start="روستای هنیز (~۲۲۰۰ م) ← چشمه تونل برفی ← جان‌پناه سیالان ← گردنه", src=W("fa", "سیالان")),
        dict(name="شمالی", start="روستای عسل‌محله (~۱۳۰۰ م) ← دشت دریاسر ← جان‌پناه یادبود ← گوسفندسرای ونی", src=W("fa", "سیالان")),
        dict(name="خط‌الرأس", start="از قلهٔ خشچال و کندیکان", src=W("fa", "سیالان"))],
     shelters=[dict(name="جان‌پناه سیالان (مسیر جنوبی)", ele=3250, src=W("fa", "سیالان")), dict(name="جان‌پناه یادبود (مسیر شمالی)", ele=1900, src=W("fa", "سیالان"))],
     notes="OSM ارتفاع را ۴۱۷۶ متر ثبت کرده است.")
peak(key="sarakchal", fa="سرکچال", en="Sarakchal", prov="تهران", range="البرز مرکزی (خلنو)",
     osm=("node/7703534164", 36.0285231, 51.5395778, 4194), wiki=(36.0284, 51.5394),
     eles={"en.wikipedia": 4210, "fa.wikipedia": 4210, "OSM": 4194}, ele=4210,
     src=[W("en", "Sarakchal"), W("fa", "سرکچال"), O("node/7703534164")],
     routes=[dict(name="یال جنوبی (تابستانی، رایج)", start="ایستگاه تله‌سیژ شمشک / روستای سپیدستان", grade="غیرفنی ولی طولانی", src=W("en", "Sarakchal"))],
     shelters=[dict(name="جان‌پناه لجنی", ele=3540, src=W("en", "Sarakchal"))],
     hazards="مسیر زمستانی جداگانه‌ای برای پرهیز از بهمن وجود دارد.")
peak(key="oshtoran", fa="اشترانکوه (سن‌بران)", en="Oshtorankuh (Sanboran)", prov="لرستان", range="زاگرس",
     osm=("node/5137591760", 33.3402396, 49.3044445, 4081), wiki=(dms(33,20,25), dms(49,18,16)),
     eles={"en.wikipedia": 4050, "OSM": 4081, "fa.wikipedia سن‌بران": 4150, "fa.wikipedia اشترانکوه": 4250}, ele=4150,
     src=[W("en", "Oshtorankuh"), W("fa", "اشترانکوه"), W("fa", "سن‌بران"), O("node/5137591760")],
     routes=[dict(name="از دربند و طیان", start="روستای دربند / ایستگاه قطار دربند ← روستای طیان", grade="پاکوب مشخص با چشمه‌های دائمی؛ معمولاً با شب‌مانی", src=W("fa", "سن‌بران"))],
     shelters=[dict(name="پناهگاه گل‌گل (ظرفیت ~۳۰ نفر)", ele=2700, src=W("fa", "سن‌بران")), dict(name="جان‌پناه چال‌کبود", ele=3650, src=W("fa", "سن‌بران"))],
     hazards="صعود زمستانی پرخطر: سرمای شدید، برف زیاد، بوران و کاهش دید، آبشارهای یخی.",
     notes="ارتفاع در منابع بسیار متفاوت است (۴۰۵۰ تا ۴۲۵۰ متر).")
peak(key="shirkuh", fa="شیرکوه", en="Shir Kuh", prov="یزد", range="کوهستان‌های مرکزی ایران",
     osm=("node/4425460409", 31.6056074, 54.0677243, 4054), wiki=(dms(31,36,21), dms(54,4,6)),
     eles={"en.wikipedia": 4055, "OSM": 4054}, ele=4055,
     src=[W("en", "Shir Kuh"), W("fa", "شیرکوه (تفت)"), O("node/4425460409")],
     routes=[dict(name="اصلی", start="منطقهٔ ییلاقی ده‌بالا (~۲۶۰۰ م، حدود ۲۰ کیلومتری تفت)", src=W("fa", "شیرکوه (تفت)"))],
     shelters=[], hazards="در زمستان سرد و پوشیده از برف.")
peak(key="tochal", fa="توچال", en="Tochal", prov="تهران", range="البرز مرکزی",
     osm=("node/27557312", 35.8843493, 51.4198766, 3955), wiki=(dms(35,53,4), dms(51,25,9)),
     eles={"en.wikipedia": 3964, "fa.wikipedia": 3964, "OSM": 3955}, ele=3964,
     src=[W("en", "Tochal"), W("fa", "قله توچال"), W("fa", "شیرپلا"), W("fa", "پلنگ‌چال"), O("node/27557312")],
     routes=[
        dict(name="دربند ← شیرپلا ← سیاه‌سنگ (رایج‌ترین)", start="دربند / سربند ← پس‌قلعه ← آبشار دوقلو", up="از شیرپلا تا قله معمولاً ۳ تا ۴ ساعت", grade="نیمهٔ دوم راه شیرپلا با کابل، نرده و پله ایمن شده", src=W("fa", "شیرپلا")),
        dict(name="جمشیدیه ← کلکچال ← پیازچال", start="بوستان جمشیدیه", src=W("fa", "قله توچال")),
        dict(name="درکه ← پلنگ‌چال", start="میدان درکه", up="درکه تا پلنگ‌چال ۲–۲٫۵ ساعت (~۶ کم)؛ پلنگ‌چال تا قله ۳–۴ ساعت", src=W("fa", "پلنگ‌چال")),
        dict(name="مسیر خاکی تله‌کابین", start="ولنجک ← ایستگاه‌های ۲، ۵ و ۷", grade="جادهٔ خاکی پرفرازونشیب حدود ۱۷ کیلومتر", src=W("fa", "قله توچال"))],
     shelters=[
        dict(name="پناهگاه پلنگ‌چال (ظرفیت ۷۰)", ele=2450, src=W("fa", "پلنگ‌چال")),
        dict(name="پناهگاه کلکچال", ele=2600, src=W("fa", "پناهگاه کلک‌چال")),
        dict(name="پناهگاه شیرپلا (ظرفیت ۱۵۰)", ele=2750, src=W("fa", "شیرپلا")),
        dict(name="جان‌پناه امیری (سیاه‌سنگ)", ele=3450, src=W("fa", "جان‌پناه سیاه‌سنگ")),
        dict(name="ایستگاه هفتم تله‌کابین / هتل توچال", ele=3700, src=W("fa", "قله توچال"), note="ویکی‌پدیای انگلیسی: ۳۷۴۰ م"),
        dict(name="جان‌پناه قلهٔ توچال", src=W("fa", "قله توچال"))],
     hazards="صاعقه روی یال جنوبی (جان‌پناه امیری به یاد کوهنوردی ساخته شد که در ۱۳۷۳ در سیاه‌سنگ صاعقه‌زده شد).")
peak(key="taftan", fa="تفتان", en="Taftan", prov="سیستان و بلوچستان", range="آتشفشانی (شرق ایران)",
     osm=("node/4393146844", 28.6005562, 61.1337167, 3927), wiki=(dms(28,36,0), dms(61,7,57)),
     eles={"en.wikipedia": 3941, "fa.wikipedia": 3941, "OSM": 3927}, ele=3941,
     src=[W("en", "Taftan (volcano)"), W("fa", "کوه تفتان"), O("node/4393146844")],
     routes=[
        dict(name="شترراه (مسیر استاندارد، یال غربی)", start="اردوگاه دره‌گل (۲۴۹۳ م)", up="پناهگاه تا قله ۳–۴ ساعت", grade="طولانی‌تر از تنگه گلو", src=W("fa", "کوه تفتان")),
        dict(name="تنگه گلو", start="اردوگاه دره‌گل", up="حدود ۳ ساعت تا پناهگاه", grade="گلوگاه باریک و حادثه‌خیز؛ مسیر استاندارد نیست", src=W("fa", "کوه تفتان"))],
     shelters=[dict(name="اردوگاه دره‌گل", ele=2493, src=W("fa", "کوه تفتان")), dict(name="پناهگاه صُبح", ele=3228, src=W("fa", "کوه تفتان"))],
     hazards="بادهای سنگین و سرد زمستانی (مسیر ۳ ساعته تا پناهگاه ممکن است بیش از ۶ ساعت شود)؛ آتشفشان نیمه‌فعال.")
peak(key="karkas", fa="کرکس", en="Karkas", prov="اصفهان", range="کوهستان کرکس",
     osm=("node/314360005", 33.4554387, 51.7997674, 3885), wiki=(dms(33,27,21), dms(51,48,0)),
     eles={"en.wikipedia": 3895, "Wikidata": 3896, "OSM": 3885}, ele=3895,
     src=[W("en", "Karkas Mountains"), W("fa", "کوهستان کرکس"), O("node/314360005")],
     routes=[
        dict(name="جنوبی (متداول‌ترین)", start="روستای کشه", up="۵ تا ۷ ساعت", src=W("fa", "کوهستان کرکس")),
        dict(name="شرقی", start="روستای طامه", up="۷ تا ۸ ساعت", src=W("fa", "کوهستان کرکس")),
        dict(name="شمال‌شرقی", start="روستای اوره", up="حدود ۶ ساعت", src=W("fa", "کوهستان کرکس")),
        dict(name="شمال‌غربی", start="روستای بیدهند", up="حدود ۶ ساعت", src=W("fa", "کوهستان کرکس"))],
     shelters=[])
peak(key="lalehzar", fa="لاله‌زار", en="Mount Lalehzar", prov="کرمان", range="کوهستان‌های مرکزی ایران",
     osm=("node/4100767773", 29.4030607, 56.8147142, 4374), wiki=(29.40506, 56.81588),
     eles={"fa.wikipedia": 4374, "OSM": 4374}, ele=4374,
     src=[W("fa", "کوه لاله‌زار"), O("node/4100767773")], routes=[], shelters=[])
peak(key="jupar", fa="جوپار", en="Mount Jupar", prov="کرمان", range="کوهستان‌های مرکزی ایران",
     osm=("node/4100767771", 29.9107857, 57.2013751, 4156), wiki=(dms(29,54,39.28), dms(57,12,6.09)),
     eles={"fa.wikipedia": 4135, "OSM": 4156}, ele=4135,
     src=[W("fa", "کوه جوپار"), O("node/4100767771")], routes=[], shelters=[],
     notes="ویکی‌پدیای فارسی «بیش از ۴۱۳۵ متر» و OSM ۴۱۵۶ متر ثبت کرده است.")
peak(key="sahand", fa="سهند (کمال)", en="Sahand", prov="آذربایجان شرقی", range="آذربایجان (آتشفشانی)",
     osm=("node/3208168908", 37.7300055, 46.4999351, 3704), wiki=(37.73003, 46.49963),
     eles={"en.wikipedia": 3707, "fa.wikipedia": 3707, "OSM": 3704}, ele=3707,
     src=[W("en", "Sahand"), W("fa", "سهند"), O("node/3208168908")], routes=[], shelters=[],
     notes="بلندترین قلهٔ سهند «کمال» نام دارد. کوهنوردی در بهار و تابستان (ویکی‌پدیای فارسی).", season="بهار و تابستان")
peak(key="alvand", fa="الوند", en="Alvand", prov="همدان", range="زاگرس",
     osm=None, wiki=(dms(34,39,51), dms(48,29,12)),
     eles={"en.wikipedia": 3580, "fa.wikipedia (فهرست قله‌ها)": 3580, "fa.wikipedia (جعبه)": 3607}, ele=3580,
     src=[W("en", "Alvand"), W("fa", "کوهستان الوند")], routes=[], shelters=[],
     notes="مختصات فقط از ویکی‌پدیا (نقطهٔ قله در OSM با این نام پیدا نشد).")
peak(key="paraw", fa="پراو", en="Mount Paraw", prov="کرمانشاه", range="زاگرس",
     osm=("node/8243491914", 34.4183514, 47.2438293, 3404), wiki=(34.418444, 47.243222),
     eles={"en.wikipedia": 3390, "Wikidata": 3386, "OSM": 3404}, ele=3390,
     src=[W("en", "Mount Paraw"), W("fa", "پراو"), O("node/8243491914")],
     routes=[dict(name="رایج", start="روستای چالابه", src=W("en", "Mount Paraw"))],
     shelters=[], notes="دو جان‌پناه و یک پناهگاه در کوهستان پراو ساخته شده (ویکی‌پدیای فارسی). غار ژرف جوجار در این کوهستان است.")
peak(key="shahvar", fa="شاهوار", en="Mount Shahvar", prov="سمنان", range="البرز شرقی",
     osm=("node/6863493708", 36.5762054, 54.7637230, 3894), wiki=(dms(36,34,45), dms(54,45,51.03)),
     eles={"fa.wikipedia": 3945, "Wikidata": 3945, "OSM": 3894}, ele=3945,
     src=[W("fa", "شاه‌وار"), O("node/6863493708")], routes=[], shelters=[],
     notes="بلندترین قلهٔ استان سمنان و البرز شرقی؛ OSM ارتفاع را ۳۸۹۴ متر ثبت کرده است.")
peak(key="bazman", fa="بزمان", en="Bazman", prov="سیستان و بلوچستان", range="آتشفشانی (جنوب‌شرق)",
     osm=("node/6052462586", 28.0761248, 60.0110756, 3488), wiki=(28.075833, 60.011111),
     eles={"en.wikipedia": 3490, "fa.wikipedia": 3490, "OSM": 3488}, ele=3490,
     src=[W("en", "Bazman"), W("fa", "کوه بزمان"), O("node/6052462586")], routes=[], shelters=[])
peak(key="kolakchal", fa="کلکچال", en="Kolakchal", prov="تهران", range="البرز مرکزی (توچال)",
     osm=("node/5825487118", 35.8582749, 51.4563296, 3341), wiki=(35.85778, 51.45417),
     eles={"en.wikipedia (توچال)": 3350, "Wikidata": 3350, "OSM": 3341}, ele=3350,
     src=[W("en", "Tochal"), W("fa", "کلک‌چال"), O("node/5825487118")],
     routes=[dict(name="جمشیدیه (مهم‌ترین)", start="بوستان جمشیدیه (انتهای خیابان فیضیه، نیاوران)", src=W("fa", "کلک‌چال")),
             dict(name="گلاب‌دره / درهٔ وزباد", start="گلاب‌دره یا وزباد", src=W("en", "Tochal"))],
     shelters=[dict(name="پناهگاه کلکچال", ele=2600, src=W("fa", "پناهگاه کلک‌چال"))])
peak(key="darabad", fa="دارآباد", en="Darabad peak", prov="تهران", range="البرز مرکزی (توچال)",
     osm=("node/4625418414", 35.8614680, 51.4978891, 3180), wiki=None,
     eles={"OSM": 3180}, ele=3180,
     src=[O("node/4625418414"), W("fa", "قله توچال")], routes=[],
     shelters=[dict(name="پناهگاه قلهٔ دارآباد", src=W("fa", "قله توچال"))],
     notes="فقط یک منبع (OSM) برای ارتفاع و مختصات؛ پیش از برنامه با نقشهٔ محلی چک کنید.")
peak(key="binalud", fa="بینالود", en="Mount Binalud", prov="خراسان رضوی", range="بینالود",
     osm=("node/341186261", 36.4267224, 58.8475510, 3231), wiki=(dms(36,25,35), dms(58,50,57)),
     eles={"en.wikipedia (OpenTopoMap)": 3220, "fa.wikipedia": 3211, "OSM": 3231}, ele=3220,
     src=[W("en", "Mount Binalud"), W("fa", "بینالود"), O("node/341186261")],
     routes=[dict(name="جبههٔ شمالی", start="روستای فریزی (گلبهار) ← یال فریزی ← درهٔ سیب", src=W("fa", "بینالود")),
             dict(name="جبههٔ جنوبی", start="روستای صومعه (۲۰ کم نیشابور) ← کتل نردبان", src=W("fa", "بینالود"))],
     shelters=[dict(name="جان‌پناه ایمانی (شمالی)", src=W("fa", "بینالود")), dict(name="جان‌پناه مدرس (شمالی)", src=W("fa", "بینالود")),
               dict(name="جان‌پناه دو شهید (جنوبی)", src=W("fa", "بینالود"))])
peak(key="dorfak", fa="درفک", en="Dorfak", prov="گیلان", range="البرز غربی",
     osm=("node/5798927098", 36.8904965, 49.6992869, 2714), wiki=(36.89051, 49.69935),
     eles={"Wikidata": 2714, "OSM": 2714, "fa.wikipedia": 2734}, ele=2714,
     src=[W("fa", "درفک"), O("node/5798927098")],
     routes=[dict(name="جبههٔ شرقی", start="سیاهکل ← دیلمان ← شاه‌شهیدان ← اربناب", src=W("fa", "درفک"))], shelters=[])
peak(key="genow", fa="گنو", en="Mount Genow", prov="هرمزگان", range="زاگرس جنوبی",
     osm=("node/11770359045", 27.4259634, 56.1717121, 2350), wiki=(27.395278, 56.099444),
     eles={"fa.wikipedia": 2347, "Wikidata": 2347, "OSM": 2350}, ele=2347,
     src=[W("fa", "کوه گنو"), O("node/11770359045")], routes=[], shelters=[],
     notes="مختصات ویکی‌داده حدود ۸ کیلومتر با نقطهٔ قله در OSM فاصله دارد؛ مختصات OSM استفاده شده است.")
peak(key="shahjahan", fa="شاه‌جهان", en="Mount Shahjahan", prov="خراسان شمالی", range="کپه‌داغ–بینالود",
     osm=("node/5324918004", 37.0327236, 57.9003257, 3067), wiki=None,
     eles={"fa.wikipedia": 3080, "Wikidata": 3080, "OSM": 3067}, ele=3080,
     src=[W("fa", "کوه شاه جهان"), W("en", "Mount Shahjahan"), O("node/5324918004")],
     routes=[dict(name="رایج", start="روستای بانیدر (امکان شب‌مانی در روستا)", src=W("fa", "کوه شاه جهان"))], shelters=[],
     notes="مختصات فقط از OSM (ویکی‌پدیا مختصات ندارد).")

out = []
for i, p in enumerate(P, 1):
    lat = lon = None; csrc = ""; cdist = None
    if p["osm"]:
        lat, lon = p["osm"][1], p["osm"][2]; csrc = "OSM"
        if p["wiki"]:
            cdist = round(dist(lat, lon, p["wiki"][0], p["wiki"][1])); csrc = "OSM + Wikipedia"
    else:
        lat, lon = p["wiki"]; csrc = "Wikipedia"
    vals = list(p["eles"].values())
    agree = sum(1 for v in vals if abs(v - p["ele"]) <= 15)
    o = dict(id=i, key=p["key"], fa=p["fa"], en=p["en"], ele=p["ele"], eleMin=min(vals), eleMax=max(vals),
             eleSources=p["eles"], eleAgree=agree, province=p["prov"], range=p["range"], lat=round(lat, 6), lon=round(lon, 6),
             coordSrc=csrc, coordDiffM=cdist, routes=p.get("routes", []), shelters=p.get("shelters", []),
             season=p.get("season"), hazards=p.get("hazards"), notes=p.get("notes"), sources=p["src"], checked=CHECKED)
    out.append(o)
doc = dict(version=1, checked=CHECKED, license="Data: OpenStreetMap contributors (ODbL); text facts from Wikipedia (CC BY-SA); Damavand camps: damavandmt.blogspot.com",
           disclaimer="اطلاعات راهنماست؛ قبل از برنامه از منابع محلی و هلال احمر بپرسید", peaks=out)
json.dump(doc, open("../../assets/peaks/iran_peaks.json", "w"), ensure_ascii=False, indent=1)
for o in out: print(o["id"], o["key"], o["ele"], o["eleMin"], o["eleMax"], "agree", o["eleAgree"], o["coordSrc"], o["coordDiffM"], len(o["routes"]), len(o["shelters"]))
