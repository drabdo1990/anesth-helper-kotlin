# AnesthAssist for Android

An offline-first perioperative anesthesia cognitive aid and clinical reference built natively in **Kotlin** and **Jetpack Compose** (Material 3), prepared for **Google Play** publishing.

> **Clinical Notice:** AnesthAssist is an educational cognitive aid for qualified anesthesia clinicians. It is not a medical device and does not replace clinical judgement, institutional protocols, or official drug labeling. Always verify every dose, concentration, and airway size independently.

---

## Key Clinical Features

- **Persistent Ephemeral Patient Header:** Weight (kg), Height (cm), Age (y), Biological Sex (F/M) with live Devine IBW/PBW, ABW40, Janmahasatian LBW, BMI, and one-tap **New Case** wipe.
- **Pre-op Workflow (4 Steps):**
  - **Assess:** Serum creatinine (`mg/dL` / `µmol/L`) with Cockcroft-Gault CrCl, RCRI, and STOP-Bang with automatic biometric derivation.
  - **Medications:** 15 perioperative medication classes (ASRA 5th ed. neuraxial anticoagulants with live CrCl matching, GLP-1, SGLT2i, ACEi/ARB, beta-blockers, etc.).
  - **Fasting:** ASA/ESAIC fasting checklist.
  - **Note & Record:** Anonymous pre-op note generator and 24-hour local anesthesia record.
- **Rapid Plan Cards:** 4 full perioperative case plans (Adult GA, Pediatric GA, Difficult Airway, High-Risk Cardiac/Vascular) with deep links.
- **Intra-op Multi-Technique Workspace:**
  - Select any combination of **GA**, **Neuraxial**, **Nerve block**, **Sedation/MAC**, and **TIVA** to reveal tailored tabs.
  - **Dosing:** 30 primary formulary medications (Adult & Pediatric with TBW lock, adult-max capping, minimum floors, and companion drugs), 50 secondary-sourced reference drugs, 6 clinical situation filters, and live **Case-Wide Local Anesthetic Toxicity Tracker** (including halved limits under 6 months of age).
  - **Airway & Ventilation:** Adult/pediatric ETT & LMA calculators, adult DLT safety floor (`< 18 y` and `< 150 cm`), and 7 PBW-based ventilation scenarios with plateau pressure severity alerts.
  - **Guided Techniques:** Step-by-step Neuraxial (adult & pediatric regimens, dermatome height tracker), Nerve Block (14 blocks with Miller pediatric bands and mandatory Left/Right/Both + Stop Before You Block gate), Sedation/MAC (ASA depth monitoring + infusions), and TIVA (manual-only infusions + `< 3 y` propofol caution).
  - **Lists:** 20 grouped checklists (including Association of Anaesthetists QRH crisis checklists) and intra-op 24-hour anesthesia record.
- **Post-op Workspace:** Apfel PONV score + ASER 2025 PONV plan, Modified Aldrete, PADSS, 4AT delirium screen, Emergence checklist, Anonymous PACU Handoff builder, and post-op record.
- **Diseases & Emergencies (185 Conditions):** Diacritic-insensitive search across Stoelting's 8e, 24 acute intraoperative emergencies, and 51 subspecialty conditions with direct links to SOS protocols and QRH crisis checklists.
- **SOS Emergency Overlay (Always Forced Dark):**
  - **LAST:** ASRA 20% lipid emulsion calculator (`< 70 kg` vs `>= 70 kg`) + `12 mL/kg` cumulative tracker.
  - **MH:** Dantrolene `2.5 mg/kg` calculator, Ryanodex & Dantrium/Revonto vial counts, and one-tap local hotline dialler.
  - **CICO:** Plans A–D with failure criteria, Help Called toggle, and repeating audio-chime apnoea timer.
- **References & Compliance:** 138 searchable cited sources with verification tier badges, side-by-side GLP-1 protocol comparison, first-launch clinical disclaimer, in-app Privacy Policy, and QRH CC BY-NC-SA 4.0 + MIT attributions.

---

## Google Play Release Readiness

- **Target SDK:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`
- **Zero Permissions:** No `INTERNET` or dangerous runtime permissions declared in `AndroidManifest.xml`
- **Zero Cloud Backup:** `android:allowBackup="false"` with `data_extraction_rules.xml` and `backup_rules.xml` excluding all local files
- **Release Optimization:** R8 code shrinking (`isMinifyEnabled = true`), resource shrinking (`isShrinkResources = true`), and `kotlinx.serialization` ProGuard keep rules configured in `app/build.gradle.kts` and `app/proguard-rules.pro`
- **Offline Assets:** Custom adaptive launcher icon, locally bundled `Plus Jakarta Sans` & `JetBrains Mono` fonts, and bundled clinical JSON datasets under `app/src/main/assets/clinical/`

## Building Locally

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

## License & Attribution

- Application source code: **MIT License** (see `LICENSE`)
- Crisis checklists adapted from the **Association of Anaesthetists Quick Reference Handbook (QRH)** under **CC BY-NC-SA 4.0** (non-commercial, share-alike).
