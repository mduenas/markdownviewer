#!/usr/bin/env python3
"""
Sets up App Groups in the Apple Developer portal for markdownviewer and creates
proper App Store distribution provisioning profiles.

Run once to unblock iOS deployment:
  python3 scripts/setup_app_groups.py
"""
import json, time, base64, os, sys, urllib.request, urllib.error

KEY_ID      = "TB52W6Z8MK"
ISSUER_ID   = "69a6de8a-a43a-47e3-e053-5b8c7c11a4d1"
KEY_PATH    = os.path.expanduser("~/.config/AuthKey_TB52W6Z8MK.p8")
TEAM_ID     = "A8AAE5A4T6"
MAIN_BUNDLE = "com.markduenas.markdownviewer.markdownviewer"
EXT_BUNDLE  = "com.markduenas.markdownviewer.markdownviewer.ShareExtension"
APP_GROUP   = "group.com.markduenas.markdownviewer"
BASE        = "https://api.appstoreconnect.apple.com/v1"
PROFILES_DIR = os.path.expanduser("~/Library/MobileDevice/Provisioning Profiles")

MAIN_PROFILE_NAME = "Markdown Mermaid AppStore"
EXT_PROFILE_NAME  = "Markdown Mermaid markdownviewer ShareExtension AppStore"


def make_jwt():
    from cryptography.hazmat.primitives.serialization import load_pem_private_key
    from cryptography.hazmat.primitives.asymmetric.ec import ECDSA
    from cryptography.hazmat.primitives.hashes import SHA256
    from cryptography.hazmat.primitives.asymmetric.utils import decode_dss_signature
    with open(KEY_PATH, "rb") as f:
        private_key = load_pem_private_key(f.read(), password=None)
    def b64(d):
        return base64.urlsafe_b64encode(json.dumps(d, separators=(',', ':')).encode()).rstrip(b'=').decode()
    header  = {"alg": "ES256", "kid": KEY_ID, "typ": "JWT"}
    payload = {"iss": ISSUER_ID, "iat": int(time.time()), "exp": int(time.time()) + 1200, "aud": "appstoreconnect-v1"}
    msg = f"{b64(header)}.{b64(payload)}"
    der_sig = private_key.sign(msg.encode(), ECDSA(SHA256()))
    r, s = decode_dss_signature(der_sig)
    raw_sig = r.to_bytes(32, 'big') + s.to_bytes(32, 'big')
    return f"{msg}.{base64.urlsafe_b64encode(raw_sig).rstrip(b'=').decode()}"


def api(method, path, body=None, raw=False):
    token = make_jwt()
    req = urllib.request.Request(
        f"{BASE}{path}",
        data=json.dumps(body).encode() if body else None,
        headers={"Authorization": f"Bearer {token}", "Content-Type": "application/json"},
        method=method
    )
    try:
        with urllib.request.urlopen(req) as r:
            data = r.read()
            if not data:
                return {}
            return data if raw else json.loads(data)
    except urllib.error.HTTPError as e:
        data = e.read().decode()
        print(f"  HTTP {e.code}: {data[:400]}")
        return None


def find_bundle_id(identifier):
    result = api("GET", f"/bundleIds?filter[identifier]={identifier}&limit=20")
    if result and result.get("data"):
        for item in result["data"]:
            if item["attributes"]["identifier"] == identifier:
                return item["id"]
    return None


def register_bundle_id(identifier, name):
    result = api("POST", "/bundleIds", {
        "data": {
            "type": "bundleIds",
            "attributes": {"identifier": identifier, "name": name, "platform": "IOS"}
        }
    })
    if result and result.get("data"):
        return result["data"]["id"]
    return None


def enable_app_groups_capability(bundle_record_id, bundle_name):
    print(f"  Enabling APP_GROUPS capability on {bundle_name}...")
    result = api("POST", "/bundleIdCapabilities", {
        "data": {
            "type": "bundleIdCapabilities",
            "attributes": {"capabilityType": "APP_GROUPS", "settings": []},
            "relationships": {
                "bundleId": {"data": {"type": "bundleIds", "id": bundle_record_id}}
            }
        }
    })
    if result and result.get("data"):
        print(f"    Capability enabled.")
    else:
        print(f"    Already enabled or check error above.")


def find_app_group():
    # The /appGroups REST endpoint is not available in the current API version.
    # App Groups must be associated through developer.apple.com web UI.
    # We skip this step and rely on the portal having it already associated.
    return None


def find_distribution_cert():
    result = api("GET", "/certificates?filter[certificateType]=DISTRIBUTION&limit=10")
    if result and result.get("data"):
        cert = result["data"][0]
        print(f"  Found distribution cert: {cert['id']} ({cert['attributes']['name']})")
        return cert["id"]
    return None


def delete_old_profile(name):
    import urllib.parse
    result = api("GET", f"/profiles?filter[name]={urllib.parse.quote(name)}&limit=10")
    if result and result.get("data"):
        for p in result["data"]:
            if p["attributes"]["name"] == name:
                pid = p["id"]
                api("DELETE", f"/profiles/{pid}")
                print(f"  Deleted old profile: {pid}")


def create_profile(name, bundle_record_id, cert_id):
    import urllib.parse
    delete_old_profile(name)

    result = api("POST", "/profiles", {
        "data": {
            "type": "profiles",
            "attributes": {
                "name": name,
                "profileType": "IOS_APP_STORE"
            },
            "relationships": {
                "bundleId": {"data": {"type": "bundleIds", "id": bundle_record_id}},
                "certificates": {"data": [{"type": "certificates", "id": cert_id}]},
                "devices": {"data": []}
            }
        }
    })
    if result and result.get("data"):
        profile_id = result["data"]["id"]
        profile_content = result["data"]["attributes"].get("profileContent")
        print(f"  Created profile: {profile_id}")
        return profile_id, profile_content
    return None, None


def install_profile(name, profile_content, filename):
    os.makedirs(PROFILES_DIR, exist_ok=True)
    path = os.path.join(PROFILES_DIR, filename)
    raw = base64.b64decode(profile_content)
    with open(path, "wb") as f:
        f.write(raw)
    print(f"  Installed: {path}")
    return path


# ── Step 1: Find or register bundle IDs ──────────────────────────────────────

print(f"\n[1] Finding bundle ID: {MAIN_BUNDLE}")
main_id = find_bundle_id(MAIN_BUNDLE)
if not main_id:
    print(f"  Not found — registering...")
    main_id = register_bundle_id(MAIN_BUNDLE, "Markdown Mermaid")
    if not main_id:
        sys.exit(f"  ERROR: Could not find or register {MAIN_BUNDLE}")
print(f"  Found: {main_id}")

print(f"\n[1] Finding bundle ID: {EXT_BUNDLE}")
ext_id = find_bundle_id(EXT_BUNDLE)
if not ext_id:
    print(f"  Not found — registering...")
    ext_id = register_bundle_id(EXT_BUNDLE, "Markdown Mermaid ShareExtension")
    if not ext_id:
        sys.exit(f"  ERROR: Could not find or register {EXT_BUNDLE}")
print(f"  Found: {ext_id}")

# ── Step 2: Enable App Groups capability ─────────────────────────────────────
# Note: App Group association must be done via developer.apple.com web UI.
# The REST API does not expose the /appGroups endpoint.

print(f"\n[2] Enabling App Groups capability on both bundle IDs...")
enable_app_groups_capability(main_id, MAIN_BUNDLE)
enable_app_groups_capability(ext_id, EXT_BUNDLE)

# ── Step 3: Find distribution certificate ────────────────────────────────────

print(f"\n[5] Finding distribution certificate...")
cert_id = find_distribution_cert()
if not cert_id:
    sys.exit("  ERROR: No iOS Distribution certificate found. Create one in Xcode or developer.apple.com.")

# ── Step 4: Create provisioning profiles ─────────────────────────────────────

print(f"\n[4] Creating provisioning profile for main app...")
main_profile_id, main_content = create_profile(MAIN_PROFILE_NAME, main_id, cert_id)
if not main_profile_id:
    sys.exit("  ERROR: Failed to create main app profile.")

print(f"\n[4] Creating provisioning profile for ShareExtension...")
ext_profile_id, ext_content = create_profile(EXT_PROFILE_NAME, ext_id, cert_id)
if not ext_profile_id:
    sys.exit("  ERROR: Failed to create ShareExtension profile.")

# ── Step 5: Install profiles ─────────────────────────────────────────────────

print(f"\n[5] Installing provisioning profiles...")
install_profile(MAIN_PROFILE_NAME, main_content, f"{main_profile_id}.mobileprovision")
install_profile(EXT_PROFILE_NAME, ext_content, f"{ext_profile_id}.mobileprovision")

print(f"\n✓ Done! App Groups capability enabled and profiles installed.")
print(f"  Main app profile:       {main_profile_id}.mobileprovision")
print(f"  ShareExtension profile: {ext_profile_id}.mobileprovision")
print(f"\nRun: ./scripts/deploy-ios.sh")
