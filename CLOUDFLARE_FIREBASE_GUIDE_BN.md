# Hossain Sobuj — GitHub, Firebase ও Cloudflare Pages গাইড

## ১. অ্যাডমিন / মালিক (Owner) লগইন নিরাপত্তা
- আপনার মালিক (Owner) ইমেইল: **`ha2420331@gmail.com`**
- নিরাপত্তার কারণে **কোনো পাসওয়ার্ড সোর্স কোড বা GitHub-এ রাখা হয়নি** (পাসওয়ার্ড হার্ডকোড করলে যে কেউ রিপো থেকে তা চুরি করতে পারে)।
- **Android অ্যাপে:** সরাসরি **`ha2420331@gmail.com`** দিয়ে **Google Sign-In** করলে আপনি স্বয়ংক্রিয়ভাবে **মালিক (Owner)** হিসেবে অ্যাডমিন প্যানেল খুলতে পারবেন।
- অ্যাডমিন প্যানেলের **ড্যাশবোর্ড** থেকে **"ডেটা সিড"** বাটনে এক ক্লিকে বাংলা প্রাথমিক ডেটা (`বাংলা`, `ইংরেজি`, `গণিত`, `সাধারণ জ্ঞান`, `জেলাভিত্তিক প্রশ্ন`, নমুনা চাকরি, প্রম্পট, সার্ভিস, ফ্রি ইনকাম সাইট, গোপনীয়তা নীতি ও শর্তাবলি) Firestore-এ যুক্ত করতে পারবেন।

## ২. অ্যাপের নাম পরে পরিবর্তন করার সহজ উপায়
একসাথে এই ৩টি ফাইলে `Hossain Sobuj` পরিবর্তন করলেই পুরো অ্যাপের নাম বদলে যাবে:
1. `app/src/main/java/com/example/core/AppConfig.kt` (`APP_NAME`)
2. `app/src/main/res/values/strings.xml` (`app_name`)
3. `metadata.json` (`name`)

## ৩. Firebase Console ও রুলস ডিপ্লয় চেকলিস্ট
এই রিপোতে যা যা রেডি আছে:
- `firestore.rules` (Owner `ha2420331@gmail.com`, `staff/{email}`, `+1` কাউন্টার, ব্লকড ইউজার চেক, ডিটারমিনিস্টিক `uid_itemId` কমেন্ট/রিপোর্ট)
- `firestore.indexes.json` (প্রয়োজনীয় সব Composite Index + `auditLogs.expireAt` TTL)
- `firestore.test.js` (সব রোল ও স্পুফিং/সেলফ-প্রমোশন অ্যাটাক টেস্ট)
- `firebase.json` (সিঙ্গেল ডেটাবেস বাইন্ডিং)

ম্যানুয়াল কমান্ড (নিজের পিসিতে):
```bash
firebase deploy --only firestore:rules,firestore:indexes
```
- **Auth Authorized Domains:** ওয়াইল্ডকার্ড (`*.pages.dev`) কাজ করে না; শুধু মূল ডোমেইন (`yourapp.pages.dev` ও কাস্টম ডোমেইন) যোগ করুন।
- **API Key Restriction:** Google Cloud Console → Credentials → HTTP referrer দিয়ে সীমাবদ্ধ করুন।
- **App Check:** রিলিজের জন্য reCAPTCHA v3 / Enterprise চালু রাখুন।
- **Email/Password Auth (যদি ওয়েবে লাগে):** Firebase Console → Authentication → Sign-in method থেকে নিজে চালু করে নিজের পাসওয়ার্ড সেট করুন।

## ৪. Cloudflare Pages (ফ্রি)
- এই রিপোর `web/_headers` ফাইলটি আপনার Flutter Web প্রজেক্টের `web/_headers`-এ রাখলে পুরোনো ভার্সন ক্যাশ হবে না।
- সাইট সীমা: সর্বোচ্চ **২০,০০০ ফাইল** এবং প্রতি ফাইল **২৫ MiB**।
- **Cloudflare R2 ঐচ্ছিক:** ফ্রি টিয়ারেও কার্ড লাগতে পারে এবং `r2.dev` রেট-লিমিটেড। তাই শুরুতে Google Drive (`/preview`, অবশ্যই *Anyone with the link*), Telegram ও YouTube ব্যবহার করাই সবচেয়ে সহজ ও ফ্রি।
