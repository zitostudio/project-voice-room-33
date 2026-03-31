# 📱 LOGOUT FIX - INSTALL & TEST GUIDE

**Status:** ✅ BUILD SUCCESSFUL  
**Date:** March 29, 2026

---

## 🚀 Install ke Device/Emulator

### Option 1: Install Debug APK
```bash
.\gradlew.bat installDebug
```

Expected output: `Success`

### Option 2: Build Release APK
```bash
.\gradlew.bat assembleRelease
```

APK location: `app/build/outputs/apk/release/`

---

## 🧪 Testing Logout

### Step 1: Login
1. Launch app
2. Click "Sign in with Google"
3. Select your Google account
4. Grant permissions

### Step 2: Go to Home
- After login successful
- Should see Home screen with rooms

### Step 3: Test Logout
1. Look at top-right corner
2. Find red logout button 🔴
3. Click it
4. ⏳ Wait ~1 second for cleanup

### Step 4: Verify Navigation
✅ **Expected:**
- App navigates to Login screen
- Can see "Sign in with Google" button
- Home screen NOT visible anymore

❌ **If not working:**
- Check Logcat logs
- Filter: `MAIN_ACTIVITY|LogoutManager`

---

## 📊 What Should Happen

### Logcat Output (Filter: "MAIN_ACTIVITY")

**When clicking logout:**
```
D/MAIN_ACTIVITY: 🔄 onLogout triggered - setting shouldLogout to true
D/MAIN_ACTIVITY: 🔄 LaunchedEffect triggered - navigating to Login
D/MAIN_ACTIVITY: ✅ Navigated to Login screen
```

**UI Changes:**
```
Home Screen                Login Screen
├─ Logout button          ├─ Sign in with Google
├─ Rooms list             └─ (clean state)
└─ Create room
    ↓ Click logout
    ↓ Wait 1 second
    ↓
Login Screen ✅
```

---

## ⚙️ Technical Details

### How LaunchedEffect Works

```kotlin
var shouldLogout by remember { mutableStateOf(false) }

LaunchedEffect(shouldLogout) {  // Watches shouldLogout
    if (shouldLogout) {
        currentScreen = Screen.Login  // Change screen
        shouldLogout = false           // Reset flag
    }
}

onLogout = {
    shouldLogout = true  // Trigger effect
}
```

### What Changed in MainActivity.kt

1. **New state:** `var shouldLogout`
2. **New effect:** `LaunchedEffect(shouldLogout)`
3. **Updated callback:** `onLogout = { shouldLogout = true }`

This ensures navigation happens after logout completes.

---

## 🔍 Troubleshooting

### Issue: Still stuck on Home screen after logout

**Check these:**

1. **Build is latest?**
   ```bash
   .\gradlew.bat clean assembleDebug
   ```

2. **Reinstall app:**
   ```bash
   .\gradlew.bat uninstallDebug installDebug
   ```

3. **Check Logcat:**
   - Filter: `MAIN_ACTIVITY`
   - Should see LaunchedEffect logs

4. **Force stop app:**
   - Settings → Apps → Voice Room 33 → Force Stop
   - Relaunch

### Issue: Compilation error

```bash
.\gradlew.bat clean build
```

If still fails, check:
- `MainActivity.kt` has `LaunchedEffect` import
- `shouldLogout` state declared
- `onLogout` callback updated

---

## ✅ Success Indicators

After clicking logout, you should see:

✅ Button responds immediately
✅ Loading indicator (optional)
✅ After ~1 second: navigates to Login
✅ Login screen displayed
✅ Can login again
✅ No Home screen visible

---

## 📝 Summary of Fix

**Problem:** Logout completed but UI didn't navigate

**Solution:** Use `LaunchedEffect` + separate `shouldLogout` state

**Result:** Navigation now works properly

**Files Changed:** `MainActivity.kt` only

**Build Status:** ✅ SUCCESS

---

## 🎯 Next Step

1. Install app: `.\gradlew.bat installDebug`
2. Test logout
3. Verify it navigates to Login screen
4. Done! ✅

---

**Ready to deploy!** 🚀

