# Third-Party Licenses & Credits

DroidMode is released under the [MIT License](LICENSE). It makes use of the following open-source libraries, fonts, and icons. Every runtime dependency uses a permissive license compatible with MIT redistribution.

## Shipped Runtime Dependencies

| Component | Artifact / Source | Author / Maintainer | License |
|:---|:---|:---|:---|
| **Porter API (`sdk-extras`, `sdk`, `protocol`)** | `com.github.d4rken-org.porter-api` ([GitHub](https://github.com/d4rken-org/porter-api)) | d4rken-org (Matthias Urhahn) & contributors; derived portions from RikkaW & thedjchi | Apache-2.0 & MIT |
| **Porter API (`shizuku-compat`)** | `com.github.d4rken-org.porter-api:shizuku-compat` ([GitHub](https://github.com/d4rken-org/porter-api)) | RikkaW (`RikkaApps/Shizuku-API`), thedjchi & d4rken-org | MIT |
| **ARSCLib** | `io.github.reandroid:ARSCLib:1.4.0` ([GitHub](https://github.com/REAndroid/ARSCLib)) | REAndroid & contributors | Apache-2.0 |
| **Android APK Signing Library (`apksig`)** | `com.android.tools.build:apksig:8.7.3` ([AOSP](https://android.googlesource.com/platform/tools/apksig)) | The Android Open Source Project (Google) | Apache-2.0 |
| **AndroidHiddenApiBypass** | `org.lsposed.hiddenapibypass:hiddenapibypass:6.1` ([GitHub](https://github.com/LSPosed/AndroidHiddenApiBypass)) | LSPosed Developers | Apache-2.0 |
| **AndroidX & Jetpack Compose** | `androidx.core`, `androidx.appcompat`, `androidx.activity`, `androidx.lifecycle`, `androidx.compose.*`, `androidx.graphics:graphics-shapes` | The Android Open Source Project (Google) | Apache-2.0 |
| **Material 3 & Material Icons** | `androidx.compose.material3`, `androidx.compose.material:material-icons-extended` | Google / Material Design | Apache-2.0 |
| **Kotlin & Kotlinx Coroutines** | `org.jetbrains.kotlin`, `org.jetbrains.kotlinx:kotlinx-coroutines-*` | JetBrains s.r.o. & contributors | Apache-2.0 |
| **Roboto Flex** | Google Fonts via `ui-text-google-fonts` ([GitHub](https://github.com/googlefonts/roboto-flex)) | The Roboto Flex Project Authors | SIL OFL 1.1 |
| **Roboto Mono** | Google Fonts via `ui-text-google-fonts` ([GitHub](https://github.com/googlefonts/RobotoMono)) | Christian Robertson / Google | Apache-2.0 |

## Development & Test-Only Dependencies (Not Shipped in APK)

| Component | Artifact | Author / Maintainer | License |
|:---|:---|:---|:---|
| **JUnit 4** | `junit:junit:4.13.2` ([junit.org](https://junit.org/junit4/)) | JUnit Team | Eclipse Public License 1.0 (EPL-1.0) |

## Upstream Projects, Inspiration & Historical Acknowledgments

| Project | Author / Maintainer | License | Attribution |
|:---|:---|:---|:---|
| **Essentials** ([sameerasw/essentials](https://github.com/sameerasw/essentials)) | Sameera Sandakelum (`sameerasw`) | MIT | DroidMode originally started as `EssentialsX`, inspired by and adapting feature patterns from Essentials (Caffeine wake-lock service & tile, Custom Animation Scales, Data SIM switching, and App Freezer UI/concepts). Copyright (c) 2025–2026 Sameera Sandakelum. |
| **NetworkSwitch** ([aunchagaonkar/NetworkSwitch](https://github.com/aunchagaonkar/NetworkSwitch)) | `aunchagaonkar` | GPL-3.0 | Acknowledged as inspiration for one-tap Quick Settings 5G/4G preferred network mode switching UX. **No source code from NetworkSwitch is copied or incorporated** — DroidMode implements preferred network mode switching independently via `cmd phone` and `dumpsys isub`, keeping DroidMode cleanly MIT-licensed. |

- **Shizuku-API (`dev.rikka.shizuku:api` & `:provider`, v1.0.0 – v1.3.0-pre6)** — Copyright (c) RikkaW ([RikkaApps/Shizuku-API](https://github.com/RikkaApps/Shizuku-API)), licensed under the **MIT License**. Replaced in `v1.3.0-pre7` by Porter API (`sdk-extras` + `shizuku-compat`).
- **Porter** — An independent continuation of Shizuku by d4rken ([porter.darken.eu](https://porter.darken.eu)).

---

## License Texts

### Apache License, Version 2.0

Applies to: Porter API (`protocol`, `sdk`, `sdk-extras`), ARSCLib, Android `apksig`, AndroidHiddenApiBypass, AndroidX / Jetpack Compose / Material 3 / Material Icons, Kotlin / Kotlinx Coroutines, and Roboto Mono.

```text
                                 Apache License
                           Version 2.0, January 2004
                        http://www.apache.org/licenses/

   TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION

   1. Definitions.

      "License" shall mean the terms and conditions for use, reproduction,
      and distribution as defined by Sections 1 through 9 of this document.

      "Licensor" shall mean the copyright owner or entity authorized by
      the copyright owner that is granting the License.

      "Legal Entity" shall mean the union of the acting entity and all
      other entities that control, are controlled by, or are under common
      control with that entity. For the purposes of this definition,
      "control" means (i) the power, direct or indirect, to cause the
      direction or management of such entity, whether by contract or
      otherwise, or (ii) ownership of fifty percent (50%) or more of the
      outstanding shares, or (iii) beneficial ownership of such entity.

      "You" (or "Your") shall mean an individual or Legal Entity
      exercising permissions granted by this License.

      "Source" form shall mean the preferred form for making modifications,
      including but not limited to software source code, documentation
      source, and configuration files.

      "Object" form shall mean any form resulting from mechanical
      transformation or translation of a Source form, including but
      not limited to compiled object code, generated documentation,
      and conversions to other media types.

      "Work" shall mean the work of authorship, whether in Source or
      Object form, made available under the License, as indicated by a
      copyright notice that is included in or attached to the work.

      "Derivative Works" shall mean any work, whether in Source or Object
      form, that is based on (or derived from) the Work and for which the
      editorial revisions, annotations, elaborations, or other modifications
      represent, as a whole, an original work of authorship.

      "Contribution" shall mean any work of authorship, including
      the original version of the Work and any modifications or additions
      to that Work or Derivative Works thereof, that is intentionally
      submitted to Licensor for inclusion in the Work by the copyright owner
      or by an individual or Legal Entity authorized to submit on behalf of
      the copyright owner.

      "Contributor" shall mean Licensor and any individual or Legal Entity
      on behalf of whom a Contribution has been received by Licensor and
      subsequently incorporated within the Work.

   2. Grant of Copyright License. Subject to the terms and conditions of
      this License, each Contributor hereby grants to You a perpetual,
      worldwide, non-exclusive, no-charge, royalty-free, irrevocable
      copyright license to reproduce, prepare Derivative Works of,
      publicly display, publicly perform, sublicense, and distribute the
      Work and such Derivative Works in Source or Object form.

   3. Grant of Patent License. Subject to the terms and conditions of
      this License, each Contributor hereby grants to You a perpetual,
      worldwide, non-exclusive, no-charge, royalty-free, irrevocable
      patent license to make, have made, use, offer to sell, sell, import,
      and otherwise transfer the Work.

   4. Redistribution. You may reproduce and distribute copies of the
      Work or Derivative Works thereof in any medium, with or without
      modifications, and in Source or Object form, provided that You
      meet the following conditions:

      (a) You must give any other recipients of the Work or
          Derivative Works a copy of this License; and
      (b) You must cause any modified files to carry prominent notices
          stating that You changed the files; and
      (c) You must retain, in the Source form of any Derivative Works
          that You distribute, all copyright, patent, trademark, and
          attribution notices from the Source form of the Work; and
      (d) If the Work includes a "NOTICE" text file as part of its
          distribution, then any Derivative Works that You distribute must
          include a readable copy of the attribution notices contained
          within such NOTICE file.

   5. Submission of Contributions. Unless You explicitly state otherwise,
      any Contribution intentionally submitted for inclusion in the Work
      by You to the Licensor shall be under the terms and conditions of
      this License, without any additional terms or conditions.

   6. Trademarks. This License does not grant permission to use the trade
      names, trademarks, service marks, or product names of the Licensor.

   7. Disclaimer of Warranty. Unless required by applicable law or
      agreed to in writing, Licensor provides the Work on an "AS IS" BASIS,
      WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
      implied.

   8. Limitation of Liability. In no event and under no legal theory,
      whether in tort (including negligence), contract, or otherwise,
      shall any Contributor be liable to You for damages arising as a
      result of this License or out of the use or inability to use the Work.

   9. Accepting Warranty or Additional Liability. While redistributing
      the Work or Derivative Works thereof, You may choose to offer,
      and charge a fee for, acceptance of support, warranty, indemnity,
      or other liability obligations consistent with this License.
```

### MIT License (Shizuku-API / `shizuku-compat`)

Applies to: `porter-api:shizuku-compat` and upstream Shizuku-API derived code (`RikkaApps/Shizuku-API`, `thedjchi/Shizuku-API`).

```text
MIT License

Copyright (c) RikkaW and contributors

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

### MIT License (Essentials — `sameerasw/essentials`)

Applies to feature patterns and concepts adapted from [sameerasw/essentials](https://github.com/sameerasw/essentials).

```text
MIT License

Copyright (c) 2025-2026 Sameera Sandakelum

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

### SIL Open Font License, Version 1.1 (Roboto Flex)

Roboto Flex is loaded dynamically via Google Fonts under the SIL Open Font License 1.1 (<https://openfontlicense.org/>).
