#!/usr/bin/env python3
"""Server-side Firestore rules tests for Kith.

Runs the ruleset against the Firebase Rules API (`projects.test`) with mocked
cross-document reads, so security rules can be verified without the Firestore
emulator or any npm dependency.

Usage:
    python3 firebase/rules_tests.py --project kith-arun
    python3 firebase/rules_tests.py --project kith-arun --account you@gmail.com

The account must be able to test rulesets on the project. The script only calls
the test endpoint; it never deploys rules or touches data.
"""

import argparse
import json
import subprocess
import sys
import urllib.error
import urllib.request

DB = "/databases/(default)/documents"

ALICE = ("uid_alice", "alice@example.com")
BOB = ("uid_bob", "bob@example.com")
MALLORY = ("uid_mallory", "mallory@example.com")

FRIEND_CODE = "KITH-ABC234"
# Far-future invite timestamps so a 7-day invite is still valid when the test runs.
BASE_MS = 4102444800000  # 2100-01-01
TEST_TIME = "2026-09-19T00:00:00Z"
INVITE_CODE = "JOIN-ABC234"
LEGACY_FRIEND_CODE = "KITH-UHEN"
LEGACY_INVITE_CODE = "JOIN-ABC234"


def auth(user):
    if user is None:
        return None
    return {"uid": user[0], "token": {"email": user[1], "email_verified": True}}


def exists_mock(path, value):
    return {"function": "exists", "args": [{"exactValue": path}], "result": {"value": value}}


def get_mock(path, data):
    return {"function": "get", "args": [{"exactValue": path}], "result": {"value": {"data": data}}}


def get_after_mock(path, data):
    return {
        "function": "getAfter",
        "args": [{"exactValue": path}],
        "result": {"value": {"data": data}},
    }


def allowlisted(*users):
    return [exists_mock(f"{DB}/allowlist/{user[1]}", True) for user in users]


def friendship(owner, friend, status):
    return get_mock(f"{DB}/users/{owner[0]}/friends/{friend[0]}", {"status": status})


def case(name, method, path, expect, user=None, data=None, existing=None, mocks=None):
    request = {"method": method, "path": f"{DB}/{path}", "time": TEST_TIME}
    user_auth = auth(user)
    if user_auth is not None:
        request["auth"] = user_auth
    if data is not None:
        request["resource"] = {"data": data}
    item = {"expectation": expect, "request": request}
    if existing is not None:
        item["resource"] = {"data": existing}
    if mocks:
        item["functionMocks"] = mocks
    return {"name": name, "case": item}


def diagnostics_data(uid="uid_alice", **overrides):
    data = {
        "schemaVersion": 1,
        "kind": "error",
        "exceptionType": "java.lang.IllegalStateException",
        "message": "boom",
        "stackTrace": "at com.arun.kith.MainActivity",
        "thread": "main",
        "appVersion": "0.1.6",
        "versionCode": 7,
        "buildType": "debug",
        "androidSdk": 34,
        "device": "Google Pixel",
        "locale": "en-IN",
        "uid": uid,
        "installId": "install-1",
        "sessionId": "session-1",
        "breadcrumbs": [],
        "createdAtEpochMs": 1700000000000,
    }
    data.update(overrides)
    return data


def invite_data(created_by="uid_alice", used=False, expires_at=BASE_MS + 604800000):
    return {
        "createdByUid": created_by,
        "createdByName": "Alice",
        "used": used,
        "createdAtEpochMs": BASE_MS,
        "expiresAtEpochMs": expires_at,
    }


def snap_data(recipients, group_id=None, **overrides):
    data = {
        "senderUid": "uid_alice",
        "senderName": "Alice",
        "recipientUids": recipients,
        "groupId": group_id,
        "groupName": None if group_id is None else "Trip",
        "mediaType": "DUAL_PHOTO",
        "hasPip": True,
        "captionFont": "CLEAN",
        "captionBold": False,
        "captionItalic": False,
        "captionUnderline": False,
        "captionGlow": False,
        "captionX": 0.5,
        "captionY": 0.82,
        "captionScale": 1.0,
        "captionRotation": 0.0,
        "captionColorArgb": -1,
        "durationMs": 0,
        "driveFileId": "drive-file-1",
        "createdAtEpochMs": 1700000000000,
        "pipCorner": "TOP_LEFT",
    }
    data.update(overrides)
    return data


def key_envelope():
    return {
        "wrappedCekBase64": "d3JhcHBlZA==",
        "cekIvBase64": "aXY=",
        "kdfSaltBase64": "c2FsdA==",
        "kdfIterations": 200000,
        "keyVersion": 1,
    }


def friend_data(friend_uid, status="REQUESTED", **overrides):
    data = {
        "uid": friend_uid,
        "displayName": "Friend",
        "email": "friend@example.com",
        "friendCode": FRIEND_CODE,
        "status": status,
        "updatedAtEpochMs": 1700000000000,
    }
    data.update(overrides)
    return data


def build_cases():
    alice_ok = allowlisted(ALICE)
    bob_ok = allowlisted(BOB)
    group_trip = {
        "name": "Trip",
        "memberUids": ["uid_alice", "uid_bob"],
        "createdByUid": "uid_alice",
        "createdAtEpochMs": 1700000000000,
    }
    trip_group_mock = get_mock(
        f"{DB}/groups/g1", {"memberUids": ["uid_alice", "uid_bob", "uid_carol"]}
    )

    cases = []

    # Diagnostics: no anonymous writes, allowlisted owners only.
    cases += [
        case("diagnostics: anonymous create denied", "create", "diagnostics/d1", "DENY",
             data=diagnostics_data(uid=None)),
        case("diagnostics: signed-in non-allowlisted denied", "create", "diagnostics/d1", "DENY",
             user=MALLORY, data=diagnostics_data(uid=MALLORY[0])),
        case("diagnostics: allowlisted create allowed", "create", "diagnostics/d1", "ALLOW",
             user=ALICE, data=diagnostics_data(), mocks=alice_ok),
        case("diagnostics: uid spoof denied", "create", "diagnostics/d1", "DENY",
             user=ALICE, data=diagnostics_data(uid="uid_bob"), mocks=alice_ok),
        case("diagnostics: oversized stack trace denied", "create", "diagnostics/d1", "DENY",
             user=ALICE, data=diagnostics_data(stackTrace="x" * 20001), mocks=alice_ok),
    ]

    # Invites: allowlisted members mint single-use, max-7-day codes.
    cases += [
        case("invite: member create allowed", "create", f"invites/{INVITE_CODE}", "ALLOW",
             user=ALICE, data=invite_data(), mocks=alice_ok),
        case("invite: non-allowlisted create denied", "create", f"invites/{INVITE_CODE}", "DENY",
             user=MALLORY, data=invite_data(created_by=MALLORY[0])),
        case("invite: expiry beyond 7 days denied", "create", f"invites/{INVITE_CODE}", "DENY",
             user=ALICE,
             data=invite_data(expires_at=BASE_MS + 604800001),
             mocks=alice_ok),
        case("invite: missing expiry denied", "create", f"invites/{INVITE_CODE}", "DENY",
             user=ALICE,
             data={
                 "createdByUid": "uid_alice",
                 "createdByName": "Alice",
                 "used": False,
                 "createdAtEpochMs": BASE_MS,
             },
             mocks=alice_ok),
        case("invite: createdByUid spoof denied", "create", f"invites/{INVITE_CODE}", "DENY",
             user=ALICE, data=invite_data(created_by="uid_bob"), mocks=alice_ok),
        case("invite: redeem update allowed", "update", f"invites/{INVITE_CODE}", "ALLOW",
             user=ALICE,
             existing=invite_data(used=False),
             data={**invite_data(used=True), "usedByUid": "uid_alice",
                   "usedAtEpochMs": 1700000001000}),
        case("invite: redeem by another uid denied", "update", f"invites/{INVITE_CODE}", "DENY",
             user=BOB,
             existing=invite_data(used=False),
             data={**invite_data(used=True), "usedByUid": "uid_alice",
                   "usedAtEpochMs": 1700000001000}),
        case("invite: expired redeem denied", "update", f"invites/{INVITE_CODE}", "DENY",
             user=ALICE,
             existing=invite_data(used=False, expires_at=1000),
             data={**invite_data(used=True), "usedByUid": "uid_alice",
                   "usedAtEpochMs": 1700000001000}),
        case("invite: redeeming twice denied", "update", f"invites/{INVITE_CODE}", "DENY",
             user=ALICE,
             existing=invite_data(used=True),
             data={**invite_data(used=True), "usedByUid": "uid_alice",
                   "usedAtEpochMs": 1700000001000}),
    ]

    # Allowlist join: must be in the same transaction as an unused invite.
    invite_path = f"{DB}/invites/{INVITE_CODE}"
    invite_unused = get_mock(invite_path, invite_data(used=False))
    invite_used_after = get_after_mock(
        invite_path,
        {**invite_data(used=True), "usedByUid": "uid_bob", "usedAtEpochMs": 1700000001000},
    )
    join_data = {
        "inviteCode": INVITE_CODE,
        "invitedByUid": "uid_alice",
        "joinedAtEpochMs": 1700000001000,
    }
    cases += [
        case("allowlist: join with unused invite allowed", "create",
             "allowlist/bob@example.com", "ALLOW", user=BOB, data={
                 **join_data, "invitedByUid": "uid_alice"},
             mocks=[exists_mock(invite_path, True), invite_unused, invite_used_after]),
        case("allowlist: join with used invite denied", "create",
             "allowlist/bob@example.com", "DENY", user=BOB, data=join_data,
             mocks=[exists_mock(invite_path, True),
                    get_mock(invite_path, invite_data(used=True)), invite_used_after]),
        case("allowlist: join with expired invite denied", "create",
             "allowlist/bob@example.com", "DENY", user=BOB, data=join_data,
             mocks=[exists_mock(invite_path, True),
                    get_mock(invite_path, invite_data(used=False, expires_at=1000)),
                    invite_used_after]),
        case("allowlist: inviter spoof denied", "create",
             "allowlist/bob@example.com", "DENY", user=BOB,
             data={**join_data, "invitedByUid": "uid_mallory"},
             mocks=[exists_mock(invite_path, True), invite_unused, invite_used_after]),
        case("allowlist: join for a different email denied", "create",
             "allowlist/bob@example.com", "DENY", user=ALICE, data=join_data,
             mocks=[exists_mock(invite_path, True), invite_unused, invite_used_after]),
        case("allowlist: legacy four-character invite join allowed", "create",
             "allowlist/bob@example.com", "ALLOW", user=BOB,
             data={**join_data, "inviteCode": LEGACY_INVITE_CODE},
             mocks=[
                 exists_mock(f"{DB}/invites/{LEGACY_INVITE_CODE}", True),
                 get_mock(f"{DB}/invites/{LEGACY_INVITE_CODE}", {
                     "createdByUid": "uid_alice", "used": False}),
                 get_after_mock(f"{DB}/invites/{LEGACY_INVITE_CODE}", {
                     "createdByUid": "uid_alice", "used": True,
                     "usedByUid": "uid_bob"}),
             ]),
    ]

    # Users: direct reads only, own record, immutable friend code.
    user_existing = {
        "displayName": "Alice",
        "email": ALICE[1],
        "friendCode": FRIEND_CODE,
        "driveConnected": False,
    }
    cases += [
        case("users: friend get allowed", "get", "users/uid_bob", "ALLOW",
             user=ALICE, mocks=alice_ok + [friendship(ALICE, BOB, "ACTIVE")]),
        case("users: non-friend get denied", "get", "users/uid_bob", "DENY",
             user=ALICE, mocks=alice_ok),
        case("users: list denied", "list", "users", "DENY", user=ALICE, mocks=alice_ok),
        case("users: update own display name allowed", "update", "users/uid_alice", "ALLOW",
             user=ALICE,
             existing=user_existing,
             data={**user_existing, "displayName": "Alice B"},
             mocks=alice_ok),
        case("users: update someone else denied", "update", "users/uid_bob", "DENY",
             user=ALICE, existing=user_existing, data={**user_existing, "displayName": "X"},
             mocks=alice_ok),
        case("users: change email denied", "update", "users/uid_alice", "DENY",
             user=ALICE, existing=user_existing,
             data={**user_existing, "email": "attacker@example.com"}, mocks=alice_ok),
        case("users: change friend code denied", "update", "users/uid_alice", "DENY",
             user=ALICE, existing=user_existing,
             data={**user_existing, "friendCode": "KITH-ZZZ234"}, mocks=alice_ok),
        case("users: drive folder id allowed", "update", "users/uid_alice", "ALLOW",
             user=ALICE, existing={**user_existing, "driveConnected": True},
             data={**user_existing, "driveConnected": True, "driveFolderId": "folder-1"},
             mocks=alice_ok),
        case("users: legacy four-character friend code allowed", "update",
             "users/uid_alice", "ALLOW", user=ALICE,
             existing={**user_existing, "friendCode": LEGACY_FRIEND_CODE},
             data={**user_existing, "friendCode": LEGACY_FRIEND_CODE,
                   "displayName": "Alice B"},
             mocks=alice_ok),
    ]

    # Friend codes: owned by the uid inside the document.
    code_data = {"uid": "uid_alice", "displayName": "Alice", "email": ALICE[1]}
    cases += [
        case("friendCodes: own create allowed", "create", f"friendCodes/{FRIEND_CODE}", "ALLOW",
             user=ALICE, data=code_data, mocks=alice_ok),
        case("friendCodes: other uid denied", "create", f"friendCodes/{FRIEND_CODE}", "DENY",
             user=ALICE, data={**code_data, "uid": "uid_bob"}, mocks=alice_ok),
        case("friendCodes: own update allowed", "update", f"friendCodes/{FRIEND_CODE}", "ALLOW",
             user=ALICE, existing=code_data,
             data={**code_data, "displayName": "Alice B"}, mocks=alice_ok),
        case("friendCodes: overwrite other user's code denied", "update",
             f"friendCodes/{FRIEND_CODE}", "DENY", user=ALICE,
             existing={**code_data, "uid": "uid_bob"}, data=code_data, mocks=alice_ok),
        case("friendCodes: legacy four-character code update allowed", "update",
             f"friendCodes/{LEGACY_FRIEND_CODE}", "ALLOW", user=ALICE,
             existing=code_data, data={**code_data, "displayName": "Alice B"},
             mocks=alice_ok),
    ]

    # Friends: status changes still need both sides or a redeemed invite.
    cases += [
        case("friends: pending edge on target allowed", "create",
             "users/uid_bob/friends/uid_alice", "ALLOW", user=ALICE,
             data=friend_data("uid_alice", status="PENDING", email=ALICE[1]),
             mocks=alice_ok),
        case("friends: forged ACTIVE without consent denied", "create",
             "users/uid_bob/friends/uid_alice", "DENY", user=BOB,
             data=friend_data("uid_alice", status="ACTIVE", email=ALICE[1]),
             mocks=bob_ok),
        case("friends: ACTIVE backed by peer request allowed", "create",
             "users/uid_alice/friends/uid_bob", "ALLOW", user=ALICE,
             data=friend_data("uid_bob", status="ACTIVE"),
             mocks=alice_ok + [friendship(BOB, ALICE, "REQUESTED")]),
        case("friends: ACTIVE with removed peer denied", "create",
             "users/uid_alice/friends/uid_bob", "DENY", user=ALICE,
             data=friend_data("uid_bob", status="ACTIVE"),
             mocks=alice_ok + [friendship(BOB, ALICE, "REMOVED")]),
        case("friends: ACTIVE backed by redeemed invite allowed", "create",
             "users/uid_alice/friends/uid_bob", "ALLOW", user=ALICE,
             data=friend_data("uid_bob", status="ACTIVE", inviteCode=INVITE_CODE),
             mocks=alice_ok + [get_mock(f"{DB}/invites/{INVITE_CODE}", {
                 "createdByUid": "uid_alice", "used": True, "usedByUid": "uid_bob"})]),
        case("friends: accept request allowed", "update",
             "users/uid_alice/friends/uid_bob", "ALLOW", user=ALICE,
             existing=friend_data("uid_bob", status="REQUESTED"),
             data=friend_data("uid_bob", status="ACTIVE"),
             mocks=alice_ok + [friendship(BOB, ALICE, "REQUESTED")]),
        case("friends: subject may remove an active edge", "update",
             "users/uid_bob/friends/uid_alice", "ALLOW", user=ALICE,
             existing=friend_data("uid_alice", status="ACTIVE"),
             data=friend_data("uid_alice", status="REMOVED"),
             mocks=alice_ok),
        case("friends: uid field must match document id", "create",
             "users/uid_alice/friends/uid_bob", "DENY", user=ALICE,
             data=friend_data("uid_carol", status="REQUESTED"), mocks=alice_ok),
    ]

    # Groups: creator-owned, max 8 members, every member an active friend.
    cases += [
        case("groups: valid create allowed", "create", "groups/g1", "ALLOW", user=ALICE,
             data=group_trip, mocks=alice_ok + [friendship(ALICE, BOB, "ACTIVE")]),
        case("groups: non-friend member denied", "create", "groups/g1", "DENY", user=ALICE,
             data=group_trip, mocks=alice_ok + [friendship(ALICE, BOB, "REMOVED")]),
        case("groups: nine members denied", "create", "groups/g1", "DENY", user=ALICE,
             data={
                 "name": "Too big",
                 "memberUids": ["uid_alice"] + [f"uid_m{i}" for i in range(8)],
                 "createdByUid": "uid_alice",
                 "createdAtEpochMs": 1700000000000,
             }, mocks=alice_ok),
        case("groups: non-creator update denied", "update", "groups/g1", "DENY", user=BOB,
             existing=group_trip, data={**group_trip, "name": "Renamed"},
             mocks=bob_ok + [friendship(BOB, ALICE, "ACTIVE")]),
    ]

    # Snaps: recipients must be active friends, or members of the named group.
    cases += [
        case("snaps: 1:1 to active friend allowed", "create", "snaps/s1", "ALLOW", user=ALICE,
             data=snap_data(["uid_bob"]),
             mocks=alice_ok + [friendship(ALICE, BOB, "ACTIVE")]),
        case("snaps: 1:1 to stranger denied", "create", "snaps/s1", "DENY", user=ALICE,
             data=snap_data(["uid_carol"]),
             mocks=alice_ok + [friendship(ALICE, ("uid_carol", "carol@example.com"), "REMOVED")]),
        case("snaps: self recipient denied", "create", "snaps/s1", "DENY", user=ALICE,
             data=snap_data(["uid_alice"]), mocks=alice_ok),
        case("snaps: nine recipients denied", "create", "snaps/s1", "DENY", user=ALICE,
             data=snap_data([f"uid_r{i}" for i in range(9)]), mocks=alice_ok),
        case("snaps: group snap to members allowed", "create", "snaps/s2", "ALLOW", user=ALICE,
             data=snap_data(["uid_bob", "uid_carol"], group_id="g1"),
             mocks=alice_ok + [trip_group_mock]),
        case("snaps: group snap to outsider denied", "create", "snaps/s2", "DENY", user=ALICE,
             data=snap_data(["uid_dave"], group_id="g1"),
             mocks=alice_ok + [trip_group_mock]),
        case("snaps: sender spoof denied", "create", "snaps/s1", "DENY", user=ALICE,
             data=snap_data(["uid_bob"], senderUid="uid_bob"),
             mocks=alice_ok + [friendship(ALICE, BOB, "ACTIVE")]),
        case("snaps: legacy doc without hasPip allowed", "create", "snaps/s1", "ALLOW",
             user=ALICE,
             data={k: v for k, v in snap_data(["uid_bob"]).items() if k != "hasPip"},
             mocks=alice_ok + [friendship(ALICE, BOB, "ACTIVE")]),
        case("snaps: non-boolean hasPip denied", "create", "snaps/s1", "DENY", user=ALICE,
             data=snap_data(["uid_bob"], hasPip="yes"),
             mocks=alice_ok + [friendship(ALICE, BOB, "ACTIVE")]),
    ]

    # Key envelopes ride in the same batch as the parent snap.
    parent_snap = {"senderUid": "uid_alice", "recipientUids": ["uid_bob"]}
    cases += [
        case("keys: sender envelope allowed", "create", "snaps/s1/keys/uid_bob", "ALLOW",
             user=ALICE, data=key_envelope(),
             mocks=alice_ok + [get_after_mock(f"{DB}/snaps/s1", parent_snap)]),
        case("keys: envelope for non-recipient denied", "create", "snaps/s1/keys/uid_carol",
             "DENY", user=ALICE, data=key_envelope(),
             mocks=alice_ok + [get_after_mock(f"{DB}/snaps/s1", parent_snap)]),
        case("keys: envelope for someone else's snap denied", "create",
             "snaps/s1/keys/uid_bob", "DENY", user=BOB, data=key_envelope(),
             mocks=bob_ok + [get_after_mock(
                 f"{DB}/snaps/s1", {"senderUid": "uid_carol", "recipientUids": ["uid_bob"]})]),
    ]

    # Seen receipts: recipient writes own entry, sender reads.
    parent_snap_mock = get_mock(f"{DB}/snaps/s1", {
        "senderUid": "uid_alice", "recipientUids": ["uid_bob"]
    })
    receipt = {
        "snapId": "s1", "uid": "uid_bob", "senderUid": "uid_alice",
        "seenAtEpochMs": 1700000000000,
    }
    cases += [
        case("seen: recipient own receipt allowed", "create", "seenReceipts/s1_uid_bob",
             "ALLOW", user=BOB, data=receipt,
             mocks=bob_ok + [parent_snap_mock, friendship(BOB, ALICE, "ACTIVE")]),
        case("seen: sender writes a receipt denied", "create", "seenReceipts/s1_uid_alice",
             "DENY", user=ALICE, data={**receipt, "uid": "uid_alice"},
             mocks=alice_ok + [parent_snap_mock]),
        case("seen: sender can get a receipt", "get", "seenReceipts/s1_uid_bob", "ALLOW",
             user=ALICE,
             existing={"snapId": "s1", "uid": "uid_bob", "senderUid": "uid_alice",
                       "seenAtEpochMs": 1700000000000},
             mocks=alice_ok),
        case("seen: recipient cannot get a receipt", "get", "seenReceipts/s1_uid_bob", "DENY",
             user=BOB,
             existing={"snapId": "s1", "uid": "uid_bob", "senderUid": "uid_alice",
                       "seenAtEpochMs": 1700000000000},
             mocks=bob_ok),
    ]

    # The sender can delete an ex-friend's key envelope; the recipient cannot.
    stored_envelope = {
        "wrappedCekBase64": "d3JhcHBlZA==", "cekIvBase64": "aXY=",
        "kdfSaltBase64": "c2FsdA==", "kdfIterations": 200000, "keyVersion": 1,
    }
    cases += [
        case("keys: sender can delete a recipient envelope", "delete",
             "snaps/s1/keys/uid_bob", "ALLOW", user=ALICE,
             existing=stored_envelope, mocks=alice_ok + [parent_snap_mock]),
        case("keys: recipient cannot delete their own envelope", "delete",
             "snaps/s1/keys/uid_bob", "DENY", user=BOB,
             existing=stored_envelope, mocks=bob_ok + [parent_snap_mock]),
    ]

    # Reactions: recipient only, small string or null.
    snap_existing = snap_data(["uid_bob"])
    cases += [
        case("reactions: recipient sets emoji allowed", "update", "snaps/s1", "ALLOW", user=BOB,
             existing=snap_existing,
             data={**snap_existing, "reactionBadge": "\u2764\uFE0F"},
             mocks=bob_ok + [friendship(BOB, ALICE, "ACTIVE")]),
        case("reactions: sender reaction denied", "update", "snaps/s1", "DENY", user=ALICE,
             existing=snap_existing,
             data={**snap_existing, "reactionBadge": "\u2764\uFE0F"}, mocks=alice_ok),
        case("reactions: oversized badge denied", "update", "snaps/s1", "DENY", user=BOB,
             existing=snap_existing,
             data={**snap_existing, "reactionBadge": "x" * 17}, mocks=bob_ok),
        case("reactions: clearing badge allowed", "update", "snaps/s1", "ALLOW", user=BOB,
             existing={**snap_existing, "reactionBadge": "\u2764\uFE0F"},
             data={**snap_existing, "reactionBadge": None},
             mocks=bob_ok + [friendship(BOB, ALICE, "ACTIVE")]),
        case("reactions: own map entry allowed", "update", "snaps/s1", "ALLOW", user=BOB,
             existing=snap_existing,
             data={**snap_existing, "reactions": {"uid_bob": "heart"}},
             mocks=bob_ok + [friendship(BOB, ALICE, "ACTIVE")]),
        case("reactions: another uid entry denied", "update", "snaps/s1", "DENY", user=BOB,
             existing=snap_existing,
             data={**snap_existing, "reactions": {"uid_alice": "fire"}}, mocks=bob_ok),
        case("reactions: unknown reaction id denied", "update", "snaps/s1", "DENY", user=BOB,
             existing=snap_existing,
             data={**snap_existing, "reactions": {"uid_bob": "shrug"}}, mocks=bob_ok),
        case("reactions: clearing own map entry allowed", "update", "snaps/s1", "ALLOW", user=BOB,
             existing={**snap_existing, "reactions": {"uid_bob": "heart"}},
             data={**snap_existing, "reactions": {}},
             mocks=bob_ok + [friendship(BOB, ALICE, "ACTIVE")]),
    ]

    return cases


def fetch_token(account):
    command = ["gcloud", "auth", "print-access-token"]
    if account:
        command += ["--account", account]
    result = subprocess.run(command, capture_output=True, text=True)
    if result.returncode != 0:
        sys.stderr.write(result.stderr)
        raise SystemExit("Could not read a gcloud access token")
    return result.stdout.strip()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--project", default="kith-arun")
    parser.add_argument("--account", default=None)
    parser.add_argument("--rules", default="firebase/firestore.rules")
    args = parser.parse_args()

    with open(args.rules, encoding="utf-8") as handle:
        rules = handle.read()

    named_cases = build_cases()
    body = {
        "source": {"files": [{"name": "firestore.rules", "content": rules}]},
        "testSuite": {"testCases": [entry["case"] for entry in named_cases]},
    }

    token = fetch_token(args.account)
    url = f"https://firebaserules.googleapis.com/v1/projects/{args.project}:test"
    request = urllib.request.Request(
        url,
        data=json.dumps(body).encode("utf-8"),
        headers={
            "Authorization": f"Bearer {token}",
            "x-goog-user-project": args.project,
            "Content-Type": "application/json",
        },
        method="POST",
    )

    try:
        with urllib.request.urlopen(request, timeout=120) as response:
            payload = json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        sys.stderr.write(error.read().decode("utf-8", errors="replace"))
        raise SystemExit(f"Rules test request failed with HTTP {error.code}")

    issues = payload.get("issues", [])
    for issue in issues:
        print(f"RULES ISSUE: {issue.get('description')}")

    results = payload.get("testResults", [])
    failures = 0
    for entry, result in zip(named_cases, results):
        state = result.get("state")
        passed = state == "SUCCESS"
        if not passed:
            failures += 1
            print(f"FAIL {entry['name']} (expected {entry['case']['expectation']})")
            for message in result.get("debugMessages", []):
                print(f"     {message}")
        else:
            print(f"ok   {entry['name']}")

    if len(results) != len(named_cases):
        failures += 1
        print(f"FAIL expected {len(named_cases)} results, got {len(results)}")

    print(f"\n{len(named_cases) - failures}/{len(named_cases)} rules tests passed")
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
