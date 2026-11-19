### 3.3.0 (2026-10-26)
* new: Switch theme packages in app - Elk, Sea and Fox - brand color, icon tints and the unlock button change together
* new: Every theme ships its own night artwork and palette instead of just dimming the day one
* new: Home shows a one-time theme guide you can pick a theme from directly
* new: The credential provider (Android 14+ Credential Manager) gets a system settings entry and a master switch
* new: Daily tip dialog redesigned as a bottom white card with a step timeline
* opt: Open database, history, create database and the icon picker dialogs now share the glass-card style
* fix: A failed unlock no longer leaves the loading dialog on screen, and its scrim no longer crushes the page to black
* fix: Some icons and the input-method keyboard kept the old brand color after a theme switch
* fix: Home could stay blank when its reveal animation was interrupted
* fix: History page raced its empty state and listed records twice after a reload
* fix: The status-bar glass band was not continuous on API 36
* fix: The credential provider could still serve credentials after its switch was turned off, and the switch was unreachable while the database was locked
* new: Theme switching now drives the launcher and in-app icons too - Sea and Fox each get their own launcher icon
* new: Search can find settings and jump straight to them; the autofill dialog gains an "ignore this app" action
* new: Attachment text dialog supports editing and a character-encoding picker
* opt: Home FAB expand gets an arc-track animation; minSdk raised to Android 7.0
* fix: Fixed several field crash batches: sync without a key file, fingerprint-unlock ANR, missing entries, locking while a themed launcher icon is active, list long-press and create-db back-navigation crashes
* fix: Empty or unreadable key files now show a clear error; OneDrive authorization waits at most 60s
* fix: Fixed a crash when the keyboard opened in browsers on some devices (e.g. HONOR) due to input-method theme conflicts
* fix: Fixed a crash when opening details of a TOTP entry whose secret contains invalid characters; fixed an occasional crash on the group detail page
* new: Launcher icons can now be picked independently - switch between default, Sea and Fox without changing the theme

### 3.2.0 (2026/10/18)
* new: Detail page background is now a dynamic frosted glass tinted by the entry icon; text switches between black and white on its own
* new: Home list, group detail and the create/edit entry screens share one glass-card style; status bar and header blend into the same glass band
* new: Redesigned password generator — monospaced password you can select and copy, plus a weak/fair/strong strength bar
* new: Home entry cards show an "Expired" badge and a TOTP countdown ring; subtitles get a small semantic icon
* opt: Password length slider corrected to 4-128, synced both ways with the input field and clamped when out of range
* opt: Search dialog now uses an opaque white panel with a pill input field; stray underlines removed
* opt: On 360dp screens the Generate button and OTP ring moved inline into the field row, ending the horizontal overflow
* fix: System Back button did nothing on the detail page
* fix: Cloud sync crashed while comparing entries holding an empty protected string, aborting the upload (#125)
* fix: A TOTP added by scan or manual entry showed no token until the entry was saved (#125)
* fix: Inconsistent gaps between list cards, some sitting flush against each other
* fix: Background animation never started on the first launch


### 3.1.0 (2026/07/22)
* new: Delete custom strings from entry advanced attributes; auto-save and sync to cloud on deletion
* opt: targetSdk upgraded to API 36
* fix: Fix night-mode adaptation for focus colors of field name/value in create-custom-field dialog
* fix: Fix CompoundButton nullability signature in GeneratePassActivity


### 3.0.0 (2026/07/12)
* new: Cloud conflict resolution UI — pick cloud or local version per field
* new: Credential Manager provider support (Android 14+)
* new: Autofill TOTP fields in browsers and apps
* new: IME keyboard entry search
* new: "Supported browsers" entry in settings, grouped by engine
* new: Version log available in German, Russian, Traditional Chinese
* opt: Night-mode adaptation for detail card and search dialog
* opt: WebDAV clears connection pool after HTTP/2 StreamReset
* fix: Fix #117 group entry first-letter sort broken
* fix: Fix Edge/Chrome browser autofill startup failure
* fix: Fix MI Browser showing no autofill UI when URL/search bar is focused
* fix: Skip remote rollback on WebDAV network failure to avoid data loss
* fix: Prefer high-confidence token when multiple TOTP candidates detected; drop code-only matches
* fix: Fix toolbar subtitle clipping


### 2.8.1
* fix bug

### 2.8.0
* Android 15 Adaptation
* webdav supports self-hosted services
* fix bug

### 2.7.2
* fix: Fix bug

### 2.7.1
* fix: Fix bug

### 2.7.0
* fix: Fix bug

### 2.6.0 
* new: Add custom icon function

### 2.5.0 (2024/05/15)
* new: Entry Detail Dynamic colors
* new: More elegant animations
* new: In-app reviews
* fix: Fix bug

### 2.4.7 (2024/04/30)
* fix: Fix bug

### 2.4.6 (2024/03/20)
* new: New password generation ui
* fix: Fix bug

### 2.4.5 (2024/03/07)
* fix: Fix bug

### 2.4.2（2024/02/26）
* new: New details page
* new: Support Keepass TOTP
* opt: Night mode color optimization
* fix: Fixed edit page icon being gray instead of image
* fix: Fixed display issue on edit entry page
* fix: Fixed the problem that the copied token is invalid after totp is automatically refreshed
* fix: Fix experience issues

### 2.4.1 (2023/05/07)
* new: In-app browser auto-fill
* new: Fetching log functions
* opt: Animation effect
* opt: The flow of auto-fill
* opt: Auto-fill of web pages
* fix: The problem of Chinese path synchronization failure in NutCloud

### 2.4.0 (2023/04/30)
* 【Add】Spanish
* 【Add】Auto-fill permission pop-up alerts
* 【Add】Pre-set header mode, fix the nut cloud webdav can not log in the problem
* 【Fix】Fix the issue of no auto-fill option
* 【Fix】Fix the issue that some apps can't auto-fill
* 【Fix】Fix the issue of failed auto-fill save

### 2.3.2 (2022/10/07)
- 【Add】Nextcloud support
* 【Fix】Fix some known issues
* 【Fix】The problem of url not being displayed

### 2.3.1 (2022/06/13)
- 【Fix】bugs

### 2.3.0 (2022/06/12)
- 【Add】Collection function
- 【Add】Auto save db after entering the background
- 【Add】Ukrainian，thank for [@IhorHordiichuk](https://github.com/IhorHordiichuk)
- 【Optimize】Open WebDav Process flow

### 2.1.10 (2022/01/05)
- 【Optimize】TOTP display

![totp_bar](https://raw.githubusercontent.com/AriaLyy/KeepassA/master/img/totpDisplay.png)
- 【Fix】Failed to create webdav database
- 【Fix】Failed to set fingerprint

### 2.1.8 (2021/12/31)
Happy New Year!!
- 【Add】Network retry，Improve link stability
- 【Add】Turkish
- 【Add】Night mode，[Setting->Theme Style](route://keepassA.com/kpa?activity=SettingActivity&type=app&scrollKey=setKeyUiSetting)
- 【Add】TOTP Bar switch，[Setting->TOTP](route://keepassA.com/kpa?activity=SettingActivity&type=app&scrollKey=setKeyUiSetting)

![totp_bar](https://raw.githubusercontent.com/AriaLyy/KeepassA/master/img/totpBar.png)
- 【Fix】After the data is created, the quick unlock is opened instead of the home page
- 【Fix】The problem of fingerprint unlocking
- 【Fix】Failed to move item
- 【Optimize】Browser auto-fill

#### 2.1.7（2021/10/18）
- 【Fix】Dialog layout is out of order
- 【Fix】Abnormal expiration time display problem

#### 2.1.6 (2021/10/17)
- 【Fix】Some carsh bug
- 【Optimize】Logic of expiration time setting

#### 2.1.5 (2021/10/06)
- 【New】Polish
- 【Fix】After modifying the data, the database cannot be opened

#### 2.1.4 (2021/9/2)
- 【New】German translation
- 【Optimize】Update some multilingual translations
- 【Fix】The password generation tool has a high probability of selecting data without numbers.
- 【Fix】The problem of failure to open some KDBV4 DB

#### 2.1.3（2021/7/13）
- 【New】KDBV4 support
- 【New】Added reminder for expired entries
- 【Fix】Group can be moved to itself
- 【Fix】Other fields of the security keyboard cannot be filled
- 【Fix】History is not sorted by time
- 【Fix】Unable to start the quick unlock interface
- 【Optimize】Safe keyboard multi-entry de-duplication

#### 2.1.2 (2021/5/29)
- 【New】Allow password to be empty
- 【New】OneDrive added prompt description
- 【Fix】The first time to install, there is no waiting animation to load
- 【Fix】Android 11 does not pop up auto-fill options
- 【Fix】When creating an entry on the homepage to a group, the number of entries on the homepage does not increase
- 【Fix】After changing the password, the icon becomes the default icon
- 【Optimize】Homepage slide to increase fade animation
- 【Optimize】Animation details

#### 2.1.1（2021/5/6）
- 【Fix】webview Crash Problem

#### 2.1（20201/5/5）
- 【New】OneDrive support
- 【New】Added French translation
- 【New】Compatible with API30
- 【Fix】Crash when saving notes
- 【Fix】When the screen is horizontal, the size of the interface is enlarged
- 【Fix】Problems caused by multiple Unlock of WebDav

#### 2.0.2 (2021/4/1)
- 【New】Close loading animation selection[Setting](route://keepassA.com/kpa?activity=SettingActivity) -> UI settings
- 【New】Does not automatically lock function[Setting](route://keepassA.com/kpa?activity=SettingActivity&type=app) -> Database settings
- 【New】Russian(40%)，Thank[@KovalevArtem](https://github.com/KovalevArtem)
- 【New】Norwegian(50%)，Thank[@Allan Nordhøy](https://github.com/comradekingu)
- 【Optimize】Optimize English translation, Thank[@comradekingu](https://github.com/comradekingu)
- 【Fix】An animation problem
- 【Fix】An application setting crash problem

#### 2.0.1（2021/3/27）
- 【Fix】Webdav login problem
- 【Fix】Multilingual issues

#### 2.0（2021/3/23）
- 【New】The recycle bin does not display the add group\entry button
- 【New】Whether to hide the status bar，[Setting](route://keepassA.com/kpa?activity=SettingActivity) -> Ui Setting
- 【New】Key login only
- 【Optimize】Lots of animations
- 【Optimize】The default icons are all MD style icons
- 【Optimize】Icon selection will use the method that pops up at the bottom
- 【Fix】The problem of invalid timing lock database
- 【Fix】The problem of missing jump animation
- 【Fix】Unable to switch historical data

#### 1.8.4 （2021/3/4）
- Refactor the logic of creating a database
- Increase the function of creating a database on Webdav

![webdavCreate](https://raw.githubusercontent.com/AriaLyy/KeepassA/master/img/webdavCreate.png)
- Fix some crashes

#### 1.8.3 (2021/2/25)
- Fix some crashes
- Upgrade kotlin version
- Remove kotlin-android-extensions

#### 1.8.2 (2021/2/17)
- Fix the crash of the software after the screen is locked
- Fix the crash of getting steam totp
- Upgrade kotlin version

#### 1.8.1 (2021/2/14)
- Fix database loading due to incomplete reading
- Fix asserts
- Add Argon2 ID support
- Add keyfile 2.0 support

#### 1.8 (2021/2/14)
- Fix a problem that webdav cannot be opened due to cache
- Optimize the speed of opening the database

#### 1.7 (2021/2/4)
- Add, When the package name does not match, the keyword will be matched from the url
- Add, Reference entry hint
- Add, [When screen lock, automatic lock database function](route://keepassA.com/kpa?activity=SettingActivity&type=app)
- Add, note add editer
- Add, User name history record function

![user_drop_down_list](https://raw.githubusercontent.com/AriaLyy/KeepassA/master/img/userDropdownList.png)
- Add, Search ignores items in the recycle bin
- Fix, In night mode, auto-fill text cannot be displayed
- Fix, Some applications cannot be automatically filled
- Fix, Some crash issues

#### 1.6 (2020/11/28)
- Auto-fill module, after fixing the associated entry, return to the application, the associated data cannot be displayed
- Auto-fill module, fix the problem that the input box data is filled incorrectly when multiple input boxes are filled
- Auto-fill module, add browser filling function
- Auto-fill module, add other buttons
- Setup module, After the unlock database, the homepage will display all entries first, [Click Settings](route://keepassA.com/kpa?activity=SettingActivity&type=db)
- Item details module，Note field automatically increase expansion and contraction functions

![ime](https://raw.githubusercontent.com/AriaLyy/KeepassA/master/img/noteExpand.png)
- Optimize the homepage flickering problem
- Thank [@DominicDesbiens](https://github.com/DominicDesbiens) for providing the Canadian French translation

#### 1.5 (2020/11/5)
- Add group search function
- Add open source protocol description
- Increase the function of moving items and groups

![ime](https://raw.githubusercontent.com/AriaLyy/KeepassA/master/img/moveData.png)
- Fix the problem that the secondary group cannot be added
- Fix a crash caused by webdav obtaining file information
- Fix some nasty crashes

#### 1.4.1 (2020/10/29)
- Upgrade android studio to 4.1
- Search and add highlight keywords
- Fix a crash problem of quick unlock

#### 1.4 (2020/10/28)
- Upgrade kotlin version
- Add group sorting function
- Add field reference function
- Add [safe keyboard](route://keepassA.com/kpa?activity=ime)

![ime](https://raw.githubusercontent.com/AriaLyy/KeepassA/master/img/ime.png)
- Fix Quickly unlock the interface, the problem that all short passwords cannot be deleted
- Fix the crash problem caused by webdav login timeout
- Fix some annoying crash problems

#### 1.3 (2020/9/22)
- Add the TOTP token setting function, edit the entry, click the add more button to display the function interface

![otp_setting](https://raw.githubusercontent.com/AriaLyy/KeepassA/master/img/otpsetting.png)

#### 1.2 (2020/9/2)
- Fix some nasty crashes

#### 1.1 (2020/8/21)
- KeepassA is open source and has been hosted on [github](https://github.com/AriaLyy/KeepassA)
- Fixed some annoying bugs

#### 1.0.1.2 (2020/7/22)
- Refactored [Fingerprint Unlock Setting Interface](route://keepassA.com/kpa?activity=FingerprintActivity)
- Add drop-down synchronization database function
- Add mobile phone root/emulator detection
- Add the function of directly deleting entries/groups
- Fix the problem that http addresses with special characters cannot be recognized
- Fix the problem that the auto-fill service cannot save data

#### 1.0.1.0 (2020/7/10)
- Fixed the issue of clicking the notification bar to notify the error when the database is locked
- TOTP increase countdown effect
- Fixed the problem that the same entry always prompts when synchronizing the database
- Fix some nasty crashes

#### 1.0.0.9 (2020/7/11)
- Fix the problem that after quick lock manually, you cannot enter other pages
- Fix the problem that the notification bar icon is too small
- Fixed the crash problem when opening the fingerprint unlock interface
- Fixed the crash of auto-fill service
- Optimize the logic of fingerprint unlock function

#### 1.0.0.7 (2020/6/14)
- Add history version dialog
- Increase vibration feedback
- Fix the problem that the dropbox open record cannot be saved

#### 1.0.0.6 (2020/6/7)
- Fix some nasty bugs
- add [Fingerprint unlock](route://keepassA.com/kpa?activity=FingerprintActivity)

#### 1.0.0.4 (2020/6/6)
- Fix some nasty bugs

#### 1.0.0.3 (2020/5/13)
- Fix some nasty bugs

#### 1.0.0.2 (2020/5/10)
- Fix some nasty bugs

#### 1.0.0.1 (2020/5/3)
- Fix some nasty bugs
