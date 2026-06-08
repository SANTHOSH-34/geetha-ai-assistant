# Permission Fix Guide - Grant All Permissions

## 🔐 How to Grant All Permissions

### Method 1: Automatic (On App Launch)

When you launch the app, a dialog will automatically appear:

**"Geetha Needs Permissions"**

- Tap **"Grant All"** to allow all permissions at once
- The app will request:
  - Microphone
  - Camera
  - Location
  - Contacts
  - Phone
  - SMS
  - Storage

### Method 2: Manual Trigger

**Long-press the Settings button** (or Emergency button) to manually trigger the permission request dialog.

### Method 3: Via Settings

1. Tap **Settings** button
2. Go to your device's **Settings → Apps → Geetha → Permissions**
3. Enable all required permissions

---

## ⚠️ MIUI/OPPO Special Instructions

If you see **"Microphone blocked by system"** even after granting permissions:

### Step-by-Step Fix:

1. **Tap "Open Settings"** in the dialog (or go to Settings → Apps → Geetha)

2. **Enable Microphone Permission:**
   - Tap **"Permissions"** → **"Microphone"** → **"Allow"**

3. **Check App Permissions (MIUI/OPPO specific):**
   - Go back to App info
   - Tap **"App permissions"** → **"Permissions"** → **"Microphone"** → **Enable**

4. **Return to Geetha** and tap the microphone button again

---

## 🔍 Verify Permissions Are Granted

After granting permissions, check the logcat:

```
D/MainActivity: ✅ All runtime permissions granted
D/MainActivity: Mic permission: granted=true, AppOps=true
D/MainActivity: ✅ Microphone permission and AppOps OK
```

If you see:
```
W/MainActivity: ⚠️ AppOps blocking microphone
```

Follow the MIUI instructions above.

---

## 🎤 Test Microphone

1. Grant all permissions
2. Tap the microphone button
3. You should see: **"Listening..."** toast
4. Speak your question
5. App should respond

---

## 📱 Quick Fix Commands

**Rebuild and install:**
```bash
./gradlew assembleDebug
./gradlew installDebug
```

**Check permissions via ADB:**
```bash
adb shell dumpsys package com.geetha.geetha | grep -A 5 "granted=true"
```

---

## ✅ Success Indicators

- ✅ No "Microphone blocked" messages
- ✅ "Listening..." appears when tapping mic
- ✅ Speech recognition works
- ✅ Logcat shows: `AppOps check: mode=0 (ALLOWED)`

---

**If issues persist, long-press Settings button to re-trigger permission request!**

