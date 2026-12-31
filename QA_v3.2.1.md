# QA v3.2.1 — Downloads URI grant bug
Screenshot: analyze failed: has no access to content://media/external/downloads/318 (Root mode)
Cause: sender sent MediaStore Downloads URI without FLAG_GRANT_READ_URI_PERMISSION; analyze only tried openInputStream.
Fix: copySource fallback chain — content stream → MediaStore DATA path direct → root cp resolved path → root cp exact display-name in /sdcard/Download (newest) → failure dialog (Pick file SAF / All-files access).
SAF picker now requests persistable grant; handleIntent takes persistable only when offered.
Manifest: MANAGE_EXTERNAL_STORAGE, READ_EXTERNAL_STORAGE≤32, READ_MEDIA_*.
Build: v3.2.1 (321), same package/key installs-over, apksigner v2+v3, sha256 6cd90396…84b5, 102891 bytes.
Untested on Pixel. Root fallback needs su grant; name fallback could pick same-named file if URI file was moved/deleted.
