# Sniper Bot (ভাগ ৩ক/৮)

**৩ক:** filter, scorer, exit, risk ও paper হিসাবের কোড এবং unit test। এগুলো এখনো অ্যাপের সাথে যুক্ত নয়।
**৩খ-১:** PaperExecutor, positions টেবিল ও DB migration (১→২)। Migration-টি ফোনে পরীক্ষা করা হয়নি।
**৩খ-২:** ৬০ সেকেন্ডের ডেটা, filter/score ও paper ট্রেড অ্যাপে যুক্ত (দাম ৫ সেকেন্ড পরপর polling)।
**৩খ-৩:** ডেভ-বিক্রি exit (ডেভের অজানা অন্য ওয়ালেট ধরা পড়ে না), স্বয়ংক্রিয় ডেভ blacklist, credit ৯০%-এ নতুন কেনা বন্ধ।
**৩খ-৪:** Trades স্ক্রিনে paper পজিশন, Scanner-এ হাতে blacklist।
**বাকি:** WebSocket দাম, সোশ্যাল যাচাই, buy/sell অনুপাত, shadow exit তুলনা, migration test, Backup RPC URL, Settings ও UI।

Solana Pump.fun স্নাইপার বটের Android অ্যাপ। **এই ভাগ পর্যন্ত কোনো ট্রেড হয় না।**

## এই ভাগে যা আছে
- প্রজেক্ট কাঠামো ও GitHub Actions-এ সই করা debug APK
- Foreground service (specialUse), wake lock, নেটওয়ার্ক অবস্থা, রিস্টার্টের পর আবার চালু, নোটিফিকেশনে Kill
- সব স্ক্রিন; যা হয়নি তা "বাকি" লেখা
- API স্ক্রিন: key পরীক্ষা, এনক্রিপ্ট করে সেভ, মোছা, প্ল্যান ও সীমা
- PumpPortal migration listener (একটি সংযোগ, নিজে থেকে reconnect)
- on-chain যাচাই: canonical PumpSwap pool, SOL pair, দাম, liquidity, ডেভ, token program, mint/freeze authority
- Room database, Scanner-এ live তালিকা, Helius credit গণনা ও ৮০/৯০/১০০% সতর্কতা

## বাকি থাকা একটি বিষয়
Backup RPC URL (Helius অচল হলে) এখনো যোগ হয়নি; ভাগ ৩-এ আসবে।

## সংস্করণ (৩০ ডিসেম্বর ২০২৬)
AGP 9.5.3, Gradle 9.9.4, Kotlin 2.4.21, KSP 2.3.16, Room 2.8.5, Compose BOM 2026.12.00, compileSdk 37.1, targetSdk 37, minSdk 26, ABI arm64-v8a, OkHttp 5.5.1।
Kotlin 2.5.0 সদ্য প্রকাশিত, তাই ইচ্ছা করে নেওয়া হয়নি।

## ১. Repo
GitHub-এ **private** repo বানান।

## ২. সই করার keystore (একবারই)
repo → **Code → Codespaces → Create codespace**, তারপর Terminal-এ:

```
cd ~
keytool -genkeypair -v -keystore sniper.jks -alias sniper -keyalg RSA -keysize 4096 -validity 10000
base64 -w 0 sniper.jks > sniper.b64
```

repo → **Settings → Secrets and variables → Actions → New repository secret**:

| নাম | মান |
|---|---|
| KEYSTORE_BASE64 | `sniper.b64`-এর পুরো লেখা |
| KEYSTORE_PASSWORD | আপনার পাসওয়ার্ড |
| KEY_ALIAS | sniper |
| KEY_PASSWORD | একই পাসওয়ার্ড |

`sniper.jks` নামিয়ে পাসওয়ার্ডসহ নিরাপদ জায়গায় রাখুন। এটি repo-তে commit করবেন না। হারালে আপডেটের জন্য অ্যাপ আনইনস্টল করতে হবে, তাতে ডেটা মুছে যাবে।

## ৩. কোড তোলা
zip ফাইলটি Codespace-এর বাঁ দিকের ফাইল তালিকায় (repo ফোল্ডারে) Upload করুন। তারপর:

```
cd /workspaces/*/
unzip -o sniper-bot-part2.zip
rm sniper-bot-part2.zip
git add -A
git commit -m "Part 2"
git push
```

## ৪. APK
**Actions** ট্যাব → Build APK → সবুজ হলে নিচের **Artifacts** থেকে নামান → zip খুলে APK ইনস্টল করুন ("Install unknown apps" অনুমতি লাগবে)।
versionCode আসে workflow-এর run number থেকে। workflow ফাইলের নাম বদলাবেন না, নাহলে গণনা ১ থেকে শুরু হবে।

## API key
- Helius: helius.dev → dashboard → API key
- Jupiter: developers.jup.ag → API key
- Telegram (ঐচ্ছিক): @BotFather → /newbot
- PumpPortal: ফ্রি stream-এ key লাগে না

key শুধু অ্যাপে দিন; কোড, GitHub বা চ্যাটে নয়।

## পরীক্ষার তালিকা (ভাগ ১ ও ২)
- [ ] ভুল Helius key বাতিল হয়, ঠিক key সেভ হয়
- [ ] Start-এর পর Home-এ "PumpPortal stream: যুক্ত"
- [ ] কিছু সময় পর Scanner-এ টোকেন আসে ও "Pool যাচাই হয়েছে" দেখায়
- [ ] দাম ও liquidity একটি পাবলিক চার্ট সাইটের সাথে মোটামুটি মেলে
- [ ] ইন্টারনেট বন্ধ করে চালু করলে stream ফিরে আসে
- [ ] Helius credit-এর সংখ্যা বাড়ে
- [ ] বট চালু রেখে রিস্টার্ট করলে আবার চালু হয়
- [ ] নতুন APK পুরোনোটার ওপর ইনস্টল হয়, key থাকে

অ্যাপ **Force stop** করলে সে নিজে চালু হয় না।

## Room schema
বিল্ডের `room-schemas` artifact রেখে দিন। database বদলানোর আগে ওটা `app/schemas/`-এ commit করতে হবে, যাতে migration পরীক্ষা করা যায়।

## যা যাচাই হয়নি
- পুরো Android বিল্ড ও ফোনে চালানো
- PumpPortal migration বার্তার field (অফিসিয়াল ডকে তালিকা নেই)
- আসল Pool account-এর byte দিয়ে decode (test-এ কৃত্রিম byte; ঠিকানা বের করা আসল উদাহরণ দিয়ে পরীক্ষিত)
- `maxSupportedTransactionVersion: 1` Helius-এ আসল call দিয়ে
- Room-এর database test (ফোন বা emulator লাগে)
