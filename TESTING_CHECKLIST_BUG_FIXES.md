# ✅ TESTING CHECKLIST - Bug Fixes

## Pre-Testing Setup

### Environment Verification
- [ ] Android Studio updated
- [ ] Project synced with Gradle
- [ ] Firebase Console accessible
- [ ] Test devices/emulator available
- [ ] Network connectivity stable
- [ ] Logcat clear and ready to monitor

### Code Verification
- [ ] RoomViewModel.kt compiled without errors
- [ ] RoomScreen.kt compiled without errors
- [ ] No unused imports or warnings
- [ ] Code formatting consistent

---

## Test Scenario 1: Listener → Host (No Ghost Avatar)

### Setup
- [ ] Start app as Admin
- [ ] Login with admin account
- [ ] Join room with participants
- [ ] Identify a "Listener" participant to promote

### Test Steps
1. [ ] Click on Listener participant
2. [ ] Click "Manage" button
3. [ ] Click "Jadikan Host" button
4. [ ] Wait for UI to update (2-3 seconds)

### Expected Results
- [ ] Listener avatar badge changes to gold (host color)
- [ ] No duplicate/ghost avatars appear
- [ ] UI updates smoothly without lag
- [ ] Participant count remains same
- [ ] No errors in Logcat

### Verification in Logcat (Tag: ROOM_VM)
```
Look for:
✓ "👑 Host transferred – old=... new=..."
or
✓ "👑 Host assigned – uid=..."

Do NOT see:
✗ "❌ Failed to check old host"
✗ "❌ Failed to transfer host"
```

### Verification in Firebase Console
- [ ] Open: Realtime Database → rooms → {roomId} → participants
- [ ] Check: Old host participant role changed to "listener"
- [ ] Check: New host participant has role "host"
- [ ] Check: Room's hostId field updated to new host UID
- [ ] No duplicate entries in participants

### Failure Recovery
If ghost avatar appears:
- [ ] Clear app cache
- [ ] Force refresh (pull down to refresh)
- [ ] Restart app
- [ ] Check Logcat for error messages

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 2: Host → Listener (Button Works)

### Setup
- [ ] Previous test completed
- [ ] Current host is the participant we just promoted
- [ ] Stay in same room

### Test Steps
1. [ ] Click on Host participant (the one we just promoted)
2. [ ] Click "Manage" button
3. [ ] Verify "Jadikan Listener" button is ENABLED (not grayed out)
4. [ ] Click "Jadikan Listener" button

### Expected Results
- [ ] Host avatar badge changes to purple (listener color)
- [ ] Button was enabled (not disabled) ✓ IMPORTANT
- [ ] UI updates smoothly
- [ ] Host automatically muted
- [ ] No ghost avatars

### Verification in Logcat (Tag: ROOM_VM)
```
Look for:
✓ "🔄 Host role removed – uid=... new role=listener"
or
✓ "🔄 changeRole OK – uid=... → listener"

Do NOT see:
✗ "❌ changeRole FAILED"
✗ "❌ Failed"
```

### Verification in Firebase Console
- [ ] Open: Realtime Database → rooms → {roomId}
- [ ] Check: hostId field is now empty "" or cleared
- [ ] Check: Participant role changed to "listener"
- [ ] Check: Participant isMuted = true (auto-muted)

### Critical Check
- [ ] "Jadikan Listener" button was ENABLED (this was the bug)
- [ ] Demotion worked successfully

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 3: Any Role → Speaker (New Feature)

### Setup
- [ ] Pick a Listener or any non-speaker participant
- [ ] Have admin account ready

### Test Steps
1. [ ] Click on participant
2. [ ] Click "Manage" button
3. [ ] Verify "Jadikan Speaker" option exists (NEW!)
4. [ ] Click "Jadikan Speaker" button

### Expected Results
- [ ] Avatar badge changes to cyan/teal (speaker color)
- [ ] Speaker can now unmute and speak
- [ ] No errors in UI or Logcat
- [ ] Feature works smoothly

### Verification in Logcat
```
Look for:
✓ "🔄 changeRole OK – uid=... → speaker"

Do NOT see:
✗ "❌ changeRole FAILED"
```

### Verification in Firebase Console
- [ ] Participant role = "speaker"
- [ ] Participant can speak and be heard in Agora

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 4: Rapid Role Changes (Stress Test)

### Setup
- [ ] Multiple participants in room
- [ ] Admin account ready
- [ ] Logcat monitoring active

### Test Steps
1. [ ] Change participant A: Listener → Host
2. [ ] Change participant B: Speaker → Listener (quickly)
3. [ ] Change participant C: Listener → Speaker (quickly)
4. [ ] Change participant A: Host → Listener (quickly)
5. [ ] Repeat 2-3 times rapidly

### Expected Results
- [ ] No crashes
- [ ] No UI freezes
- [ ] All role changes complete successfully
- [ ] Data remains consistent
- [ ] No ghost avatars at any point

### Verification in Logcat
- [ ] No error messages
- [ ] All role changes logged successfully
- [ ] No "Failed" messages

### Verification in Firebase
- [ ] All participants show correct roles
- [ ] hostId is correct (pointing to current host)
- [ ] No orphaned data

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 5: Network Delay Simulation

### Setup
- [ ] On Android emulator: Simulate slow network
  - [ ] Emulator → Extended Controls → Throttling → SLOW
- [ ] Or on device: Use WiFi with intentional latency

### Test Steps
1. [ ] Change Listener → Host
2. [ ] Wait longer than usual (role change should still work)
3. [ ] Change Host → Listener
4. [ ] Monitor network delay vs UI update delay

### Expected Results
- [ ] Role changes complete despite network delay
- [ ] No UI corruption
- [ ] Data eventually consistent
- [ ] No ghost avatars
- [ ] Graceful error handling if network drops

### Verification
- [ ] Check Logcat for timeout errors
- [ ] Firebase shows correct final state

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 6: Role Change with User Disconnection

### Setup
- [ ] Multiple participants in room
- [ ] Ready to simulate disconnection

### Test Steps
1. [ ] Change Listener → Host
2. [ ] Immediately disconnect device (turn off WiFi/cellular)
3. [ ] Wait 5 seconds
4. [ ] Reconnect device

### Expected Results
- [ ] No crash or ANR (Application Not Responding)
- [ ] Role change completes after reconnection
- [ ] Data eventually consistent
- [ ] UI handles disconnection gracefully

### Verification
- [ ] Check Firebase for final state
- [ ] Verify consistency after reconnection

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 7: Multiple Admins Simultaneously

### Setup
- [ ] Two admin accounts
- [ ] Two devices/emulators
- [ ] Same room

### Test Steps
- **Device 1 Admin**:
  1. [ ] Change Listener → Host
- **Device 2 Admin**:
  2. [ ] Wait 1 second
  3. [ ] Try to change same Listener → Admin

### Expected Results
- [ ] Device 2 operation completes (doesn't crash)
- [ ] Eventually consistent state
- [ ] Both devices show same final state
- [ ] No race condition issues

### Verification
- [ ] Both devices see same participant roles
- [ ] Logcat shows proper logging on both
- [ ] Firebase shows consistent state

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 8: Listen-Only User (Verification)

### Setup
- [ ] Have Listener participant in room
- [ ] Admin ready

### Test Steps
1. [ ] Make listener unmuted (if possible)
2. [ ] Change to Speaker
3. [ ] Verify speaker can unmute and speak
4. [ ] Change back to Listener
5. [ ] Verify auto-muted

### Expected Results
- [ ] Speaker role allows speaking
- [ ] Listener role auto-mutes
- [ ] Microphone state syncs with role

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 9: Logcat Message Verification

### Setup
- [ ] Logcat filter: `ROOM_VM`
- [ ] Perform all role changes from scenarios 1-3

### Expected Messages
```
✓ 👑 Host assigned – uid=...
✓ 👑 Host transferred – old=... new=...
✓ 🔄 Host role removed – uid=...
✓ 🔄 changeRole OK – uid=...
✓ 👥 Participants updated: [list of participants]
```

### Should NOT See
```
✗ ❌ Failed to check old host
✗ ❌ Failed to assign host
✗ ❌ Failed to transfer host
✗ ❌ changeRole FAILED
✗ Exception in changeParticipantRole
```

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 10: UI Responsiveness

### Setup
- [ ] Multiple participants (5+)
- [ ] Admin performing role changes

### Test Steps
1. [ ] Change roles of different participants
2. [ ] Observe UI update speed
3. [ ] Check for lag or freezes
4. [ ] Monitor frame rate (if possible)

### Expected Results
- [ ] UI updates smoothly (within 1-2 seconds)
- [ ] No noticeable lag
- [ ] Animations are fluid
- [ ] No dropped frames

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 11: Firebase Data Integrity

### Setup
- [ ] Complete all previous tests
- [ ] Have Firebase Console open

### Final Verification
- [ ] No orphaned participant entries
- [ ] No stale hostId values
- [ ] All role values are valid
- [ ] isMuted states are correct
- [ ] No duplicate entries
- [ ] Participant count matches UI count

**Status**: ✅ PASS / ❌ FAIL

---

## Test Scenario 12: Edge Cases

### Edge Case 1: Empty Room
- [ ] Room with no participants
- [ ] Try role changes (should not crash)

### Edge Case 2: Single Participant
- [ ] Room with only 1 participant (host)
- [ ] Try to demote host (should work)

### Edge Case 3: Host Leaves Room
- [ ] Host leaves while as host
- [ ] Check hostId handling
- [ ] New host should be selected (if configured)

### Edge Case 4: Same Participant
- [ ] Try to change role to same role
- [ ] Button should be disabled
- [ ] If clicked, should handle gracefully

**Status**: ✅ PASS / ❌ FAIL

---

## Summary Results

| Scenario | Result | Notes |
|----------|--------|-------|
| 1. Listener → Host | ✅/❌ | |
| 2. Host → Listener | ✅/❌ | |
| 3. Any → Speaker | ✅/❌ | |
| 4. Rapid Changes | ✅/❌ | |
| 5. Network Delay | ✅/❌ | |
| 6. Disconnection | ✅/❌ | |
| 7. Multi-Admin | ✅/❌ | |
| 8. Listen-Only | ✅/❌ | |
| 9. Logcat Messages | ✅/❌ | |
| 10. UI Responsiveness | ✅/❌ | |
| 11. Data Integrity | ✅/❌ | |
| 12. Edge Cases | ✅/❌ | |

---

## Overall Test Result

### ✅ ALL TESTS PASSED
- Ready for production deployment
- No issues found
- Data consistency verified
- User experience smooth

### ⚠️ SOME TESTS FAILED
- Document failed tests below
- Do NOT deploy yet
- Troubleshoot issues
- Re-test after fixes

### ❌ CRITICAL FAILURES
- Immediate rollback recommended
- Investigate critical issues
- Fix code problems
- Re-test from beginning

---

## Failed Tests Documentation

### Test: _______________
**Issue**: 
**Logcat Error**:
```
[paste error message]
```
**Firebase State**:
```
[describe what's in Firebase]
```
**Reproduction Steps**:
1. 
2. 
3. 

**Analysis**:

**Recommended Action**:

---

## Sign-Off

**Tested By**: ________________
**Date**: ________________
**Time**: ________________
**Device/Emulator**: ________________
**Result**: ✅ PASS / ⚠️ PARTIAL / ❌ FAIL

**Approved for Deployment**: ☐ YES / ☐ NO / ☐ CONDITIONAL

**Conditions (if any)**:

---

## Post-Testing Action Items

- [ ] Document all passed tests
- [ ] Fix any failed tests
- [ ] Re-test failed scenarios
- [ ] Get sign-off from QA lead
- [ ] Deploy to staging
- [ ] Final production deployment

---

**Testing Complete!**

If all tests passed ✅, the app is ready for deployment.
If tests failed ❌, address issues before deployment.

For assistance, refer to documentation:
- QUICK_REFERENCE_FIXES.md - Quick guide
- AVATAR_HANTU_ROLE_CHANGE_FIX.md - Detailed analysis
- VISUAL_GUIDE_BUG_FIXES.md - Visual explanations

