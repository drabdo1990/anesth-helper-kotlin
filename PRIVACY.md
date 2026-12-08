# Privacy Policy — AnesthAssist (Android)

**Effective Date:** December 2026  
**Clinical Lead & Maintainer:** Dr. Mohamed Abdelwahab ([@drabdo1990](https://github.com/drabdo1990))

---

## 1. 100% Offline & Zero Network Access

AnesthAssist for Android is built as a strictly offline perioperative cognitive aid:

* **Zero Permissions:** The Android app requests **zero dangerous permissions** and **no `INTERNET` permission** (`AndroidManifest.xml`). It cannot transmit data over any network.
* **No Analytics, Telemetry, or Ads:** The app contains no analytics SDKs, crash trackers, advertising SDKs, or third-party tracking libraries.

---

## 2. Ephemeral Patient Biometrics (RAM-Only)

* **Volatile Memory Only:** Patient weight, height, age, biological sex, serum creatinine, risk score selections, drug doses, local anesthetic logs, and block height readings stay strictly in volatile RAM.
* **Immediate Wipe:** Tapping **New Case** or closing the app clears all patient biometric numbers and calculated outputs from memory.

---

## 3. Local-Only Storage & 24-Hour Anesthesia Record

### Non-Identifiable App Preferences (`anesthassist_prefs`)
Stored privately on-device using Jetpack DataStore:
* Appearance theme (System / Dark / Light)
* Preferred adult weight scalar and serum creatinine unit (`mg/dL` or `µmol/L`)
* Timer audio alert toggle
* Routine checklist tick marks and first-launch clinical disclaimer acknowledgement

### MH Hotline Contact (never saved)
The optional local Malignant Hyperthermia hotline typed in Settings is kept in memory only. It is forgotten when the app is closed; **New Case** does not clear it.

### Optional 24-Hour Anesthesia Record (`anesthassist_record`)
* **Private Device Storage Only:** Timed free-text entries recorded in Pre-op, Intra-op, or Post-op are stored in a separate private on-device DataStore with Android cloud backup explicitly disabled (`android:allowBackup="false"` plus `data_extraction_rules.xml` and `backup_rules.xml` excluding all app files).
* **Automatic & Manual Wipe:** Tapping **New Case** wipes all record entries immediately. Stored entries are also automatically purged when the app is opened or resumed more than **24 hours** after the first entry was added.
* **No Identifiers:** Never enter patient names, dates of birth, room numbers, or hospital record numbers. Entries leave the device only if you explicitly copy them to the clipboard.

You can permanently erase all saved preferences and any active anesthesia record at any time via **Settings → Erase Saved Settings & Record**.

---

## 4. Clinical Responsibility & Licensing

AnesthAssist is a cognitive aid and educational reference for qualified clinicians — it is not a medical device and does not replace independent clinical judgement or institutional protocols. Crisis checklists incorporate adapted material from the Association of Anaesthetists Quick Reference Handbook (QRH) under **CC BY-NC-SA 4.0** (free, non-commercial distribution).

---

## 5. Contact

For questions regarding this privacy policy:
* **Dr. Mohamed Abdelwahab** — GitHub: [@drabdo1990](https://github.com/drabdo1990)
