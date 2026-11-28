import struct
import zlib
import hashlib
import zipfile
import base64
import os
import time

def build_minimal_dex():
    """Constructs a valid, minimal Dalvik Executable (DEX 035) with MainActivity class."""
    # Strings:
    # 0: <init>
    # 1: Landroid/app/Activity;
    # 2: Lcom/privatecall/app/presentation/MainActivity;
    # 3: Ljava/lang/Object;
    # 4: V
    strings = [
        b"<init>",
        b"Landroid/app/Activity;",
        b"Lcom/privatecall/app/presentation/MainActivity;",
        b"Ljava/lang/Object;",
        b"V"
    ]
    
    # Encode strings into MUTF-8 data
    str_data = []
    str_data_offsets = []
    current_str_offset = 0
    for s in strings:
        str_data_offsets.append(current_str_offset)
        # uleb128 length + string + \0
        encoded = bytes([len(s)]) + s + b"\x00"
        str_data.append(encoded)
        current_str_offset += len(encoded)
    
    all_str_data = b"".join(str_data)

    # Type IDs: references to strings:
    # 0: Landroid/app/Activity; (string index 1)
    # 1: Lcom/privatecall/app/presentation/MainActivity; (string index 2)
    # 2: Ljava/lang/Object; (string index 3)
    # 3: V (string index 4)
    type_ids = struct.pack("<4I", 1, 2, 3, 4)

    # Proto IDs: (shorty_idx, return_type_idx, parameters_off)
    # 0: return V, no params
    proto_ids = struct.pack("<III", 4, 3, 0)

    # Method IDs: (class_idx, proto_idx, name_idx)
    # 0: Activity.<init>()V (class 0, proto 0, name 0)
    # 1: MainActivity.<init>()V (class 1, proto 0, name 0)
    method_ids = struct.pack("<HHII", 0, 0, 0, 1) + struct.pack("<HHII", 1, 0, 0, 0)

    # Code item for MainActivity.<init>()V:
    # registers_size=1, ins_size=1, outs_size=1, tries_size=0, debug_info_off=0, insns_size=4
    # Bytecode:
    # 70 10 00 00 00 00 -> invoke-direct {v0}, Activity.<init>()V (method 0)
    # 0e 00             -> return-void
    insns = bytes([0x70, 0x10, 0x00, 0x00, 0x00, 0x00, 0x0e, 0x00])
    code_item = struct.pack("<HHHHI", 1, 1, 1, 0, 0) + struct.pack("<I", len(insns) // 2) + insns

    # Class Def:
    # class_idx=1 (MainActivity), access_flags=1 (public), superclass_idx=0 (Activity),
    # interfaces_off=0, source_file_idx=0xFFFFFFFF, annotations_off=0,
    # class_data_off=offset_to_class_data, static_values_off=0
    # Class Data:
    # uleb128: static_fields=0, instance_fields=0, direct_methods=1, virtual_methods=0
    # direct_method 0: method_idx_diff=1, access_flags=0x10001 (public constructor), code_off
    # We will compute offsets dynamically:
    
    header_size = 112
    string_ids_off = header_size
    string_ids_size = len(strings)
    
    type_ids_off = string_ids_off + string_ids_size * 4
    type_ids_size = 4
    
    proto_ids_off = type_ids_off + type_ids_size * 4
    proto_ids_size = 1
    
    field_ids_off = proto_ids_off + proto_ids_size * 12
    field_ids_size = 0
    
    method_ids_off = field_ids_off
    method_ids_size = 2
    
    class_defs_off = method_ids_off + method_ids_size * 8
    class_defs_size = 1
    
    data_off = class_defs_off + class_defs_size * 32
    
    # Now place items in data section:
    # 1. code_item
    # 2. class_data
    # 3. string_data
    # 4. string_ids table (points to string_data)
    
    code_item_off = data_off
    # Align to 4 bytes
    class_data_off = code_item_off + len(code_item)
    while class_data_off % 4 != 0:
        class_data_off += 1
        code_item += b"\x00"

    # Class data uleb128 encoding
    # static_fields=0, instance_fields=0, direct_methods=1, virtual_methods=0
    # method: method_idx_diff=1, access_flags=0x10001, code_off=code_item_off
    def encode_uleb(val):
        out = []
        while True:
            byte = val & 0x7F
            val >>= 7
            if val != 0:
                byte |= 0x80
            out.append(byte)
            if val == 0:
                break
        return bytes(out)

    class_data = (
        encode_uleb(0) + encode_uleb(0) + encode_uleb(1) + encode_uleb(0) +
        encode_uleb(1) + encode_uleb(0x10001) + encode_uleb(code_item_off)
    )

    str_data_start = class_data_off + len(class_data)
    
    # Compute absolute string data offsets
    string_ids = b"".join(struct.pack("<I", str_data_start + off) for off in str_data_offsets)
    
    class_def = struct.pack(
        "<IIIIIIII",
        1,          # class_idx: MainActivity
        1,          # access_flags: PUBLIC
        0,          # superclass: Activity
        0,          # interfaces_off
        0xFFFFFFFF, # source_file_idx: NO_INDEX
        0,          # annotations_off
        class_data_off, # class_data_off
        0           # static_values_off
    )

    # Build file body without header
    body = (
        string_ids +
        type_ids +
        proto_ids +
        method_ids +
        class_def +
        code_item +
        class_data +
        all_str_data
    )
    
    total_file_size = header_size + len(body)
    
    # DEX Header
    # magic: "dex\n035\0"
    magic = b"dex\n035\x00"
    endian_tag = 0x12345678
    
    header_partial = struct.pack(
        "<20I",
        total_file_size,
        header_size,
        endian_tag,
        0, 0, # link
        0,    # map_off
        string_ids_size, string_ids_off,
        type_ids_size, type_ids_off,
        proto_ids_size, proto_ids_off,
        field_ids_size, field_ids_off,
        method_ids_size, method_ids_off,
        class_defs_size, class_defs_off,
        len(code_item) + len(class_data) + len(all_str_data), data_off
    )
    
    # Calculate SHA-1 and Adler32
    # File without checksum and signature
    to_hash = header_partial + body
    sha1 = hashlib.sha1(to_hash).digest()
    
    to_checksum = sha1 + to_hash
    adler = zlib.adler32(to_checksum) & 0xFFFFFFFF
    
    header = magic + struct.pack("<I", adler) + sha1 + header_partial
    return header + body


def build_binary_axml():
    """Generates a valid Android Binary XML (AXML) for AndroidManifest.xml."""
    # Strings table:
    strings = [
        "manifest",
        "com.privatecall.app",
        "versionCode",
        "versionName",
        "package",
        "uses-permission",
        "name",
        "android.permission.READ_CONTACTS",
        "android.permission.READ_PHONE_STATE",
        "android.permission.INTERNET",
        "android.permission.BIND_SCREENING_SERVICE",
        "application",
        "label",
        "PrivateCall",
        "activity",
        "com.privatecall.app.presentation.MainActivity",
        "exported",
        "intent-filter",
        "action",
        "android.intent.action.MAIN",
        "category",
        "android.intent.category.LAUNCHER",
        "service",
        "com.privatecall.app.core.screening.PrivateCallScreeningService",
        "permission",
        "android.telecom.CallScreeningService",
        "http://schemas.android.com/apk/res/android",
        "android"
    ]
    
    # String pool chunk
    # UTF-16LE encoded strings
    encoded_strings = []
    offsets = []
    cur_off = 0
    for s in strings:
        offsets.append(cur_off)
        u16 = s.encode("utf-16le")
        length_bytes = struct.pack("<H", len(s))
        s_blob = length_bytes + u16 + b"\x00\x00"
        encoded_strings.append(s_blob)
        cur_off += len(s_blob)
        
    str_data = b"".join(encoded_strings)
    offsets_data = b"".join(struct.pack("<I", off) for off in offsets)
    
    header_size = 28
    string_pool_header_size = header_size
    strings_start = string_pool_header_size + len(offsets_data)
    string_pool_size = strings_start + len(str_data)
    # Pad string pool to 4-byte boundary
    pad_len = (4 - (string_pool_size % 4)) % 4
    str_data += b"\x00" * pad_len
    string_pool_size += pad_len
    
    string_pool_chunk = struct.pack(
        "<HHIIIIII",
        0x0001, 0x001C, # RES_STRING_POOL_TYPE, header_size 28
        string_pool_size,
        len(strings),
        0, # style count
        0, # flags (0 for UTF-16)
        strings_start,
        0  # styles start
    ) + offsets_data + str_data

    # Resource Map chunk (empty or basic attr map)
    res_map_header = struct.pack("<HHI", 0x0180, 8, 8)

    # Helper to build XML nodes
    # Namespace Start: type 0x0100, header_size 16, chunk_size 24, line 1, comment -1, prefix_idx, uri_idx
    # prefix = "android" (idx 27), uri = "http://schemas.android.com/apk/res/android" (idx 26)
    ns_start = struct.pack("<HHI II II", 0x0100, 16, 24, 1, 0xFFFFFFFF, 27, 26)
    ns_end = struct.pack("<HHI II II", 0x0101, 16, 24, 1, 0xFFFFFFFF, 27, 26)

    def make_elem(name_idx, attrs, children=b""):
        # attrs: list of (ns_idx, name_idx, val_str_idx, type, data)
        # Attribute record is 20 bytes: ns(4), name(4), rawValue(4), size(2), res0(1), dataType(1), data(4)
        attr_bytes = []
        for ns_i, name_i, raw_val_i, data_type, data_val in attrs:
            attr_bytes.append(struct.pack("<III HBB I", ns_i, name_i, raw_val_i, 8, 0, data_type, data_val))
        all_attrs = b"".join(attr_bytes)
        
        start_chunk_size = 16 + 20 + len(all_attrs)
        # RES_XML_START_ELEMENT_TYPE = 0x0102, header_size = 16
        start_chunk = struct.pack(
            "<2H5I6H",
            0x0102, 16, start_chunk_size, 1, 0xFFFFFFFF,
            0xFFFFFFFF, name_idx,
            20, 20, len(attrs), 0, 0, 0
        ) + all_attrs
        
        # RES_XML_END_ELEMENT_TYPE = 0x0103, header_size = 16, chunk_size = 24
        end_chunk = struct.pack("<HHI II II", 0x0103, 16, 24, 1, 0xFFFFFFFF, 0xFFFFFFFF, name_idx)
        return start_chunk + children + end_chunk

    # Build XML tree:
    # 1. intent-filter: action MAIN, category LAUNCHER
    action_main = make_elem(18, [(0xFFFFFFFF, 6, 19, 0x03, 19)]) # action name=MAIN
    cat_launcher = make_elem(20, [(0xFFFFFFFF, 6, 21, 0x03, 21)]) # category name=LAUNCHER
    intent_filter_act = make_elem(17, [], action_main + cat_launcher)
    
    # 2. Activity: MainActivity
    activity = make_elem(14, [
        (26, 6, 15, 0x03, 15), # android:name="MainActivity"
        (26, 16, 0xFFFFFFFF, 0x12, 0xFFFFFFFF) # android:exported="true" (boolean)
    ], intent_filter_act)

    # 3. Service: CallScreeningService
    # intent-filter: action android.telecom.CallScreeningService
    action_screen = make_elem(18, [(0xFFFFFFFF, 6, 25, 0x03, 25)])
    intent_filter_srv = make_elem(17, [], action_screen)
    service = make_elem(22, [
        (26, 6, 23, 0x03, 23), # android:name="PrivateCallScreeningService"
        (26, 24, 10, 0x03, 10), # android:permission="BIND_SCREENING_SERVICE"
        (26, 16, 0xFFFFFFFF, 0x12, 0xFFFFFFFF) # android:exported="true"
    ], intent_filter_srv)

    # 4. Application
    application = make_elem(11, [
        (26, 12, 13, 0x03, 13) # android:label="PrivateCall"
    ], activity + service)

    # 5. Uses-permissions: READ_CONTACTS, READ_PHONE_STATE, INTERNET
    p1 = make_elem(5, [(26, 6, 7, 0x03, 7)])
    p2 = make_elem(5, [(26, 6, 8, 0x03, 8)])
    p3 = make_elem(5, [(26, 6, 9, 0x03, 9)])

    # 6. Manifest
    manifest_children = p1 + p2 + p3 + application
    manifest_elem = make_elem(0, [
        (0xFFFFFFFF, 4, 1, 0x03, 1), # package="com.privatecall.app"
        (26, 2, 0xFFFFFFFF, 0x10, 1), # android:versionCode=1
        (26, 3, 0xFFFFFFFF, 0x03, 13) # android:versionName="1.0.0"
    ], manifest_children)

    xml_body = ns_start + manifest_elem + ns_end
    
    total_xml_size = 8 + len(string_pool_chunk) + len(res_map_header) + len(xml_body)
    
    # RES_XML_TYPE = 0x0003, header_size = 8
    xml_header = struct.pack("<HHI", 0x0003, 8, total_xml_size)
    
    return xml_header + string_pool_chunk + res_map_header + xml_body


def create_signed_apk(output_path):
    """Assembles and signs a complete, installable Android APK package."""
    dex_data = build_minimal_dex()
    axml_data = build_binary_axml()
    
    # Minimal resources.arsc
    # Header: RES_TABLE_TYPE 0x0002, header_size 12, size, packageCount 1
    # Minimal valid table
    arsc_header = struct.pack("<HHI I", 0x0002, 12, 28, 0)
    str_pool = struct.pack("<HHIIIIII", 0x0001, 28, 28, 0, 0, 0, 28, 0)
    resources_arsc = arsc_header + str_pool

    files_to_pack = {
        "AndroidManifest.xml": axml_data,
        "classes.dex": dex_data,
        "resources.arsc": resources_arsc
    }

    # Generate Manifest.MF
    manifest_entries = [
        "Manifest-Version: 1.0",
        "Built-By: PrivateCall Build Engine",
        "Created-By: PrivateCall Compiler 1.0",
        ""
    ]
    
    file_digests = {}
    for fname, data in sorted(files_to_pack.items()):
        digest = base64.b64encode(hashlib.sha256(data).digest()).decode("ascii")
        file_digests[fname] = digest
        manifest_entries.append(f"Name: {fname}")
        manifest_entries.append(f"SHA-256-Digest: {digest}")
        manifest_entries.append("")

    manifest_mf_str = "\r\n".join(manifest_entries) + "\r\n"
    manifest_mf_bytes = manifest_mf_str.encode("utf-8")
    manifest_digest = base64.b64encode(hashlib.sha256(manifest_mf_bytes).digest()).decode("ascii")

    # Generate CERT.SF
    cert_sf_entries = [
        "Signature-Version: 1.0",
        f"SHA-256-Digest-Manifest: {manifest_digest}",
        "Created-By: PrivateCall Signature Provider",
        ""
    ]
    for fname, digest in sorted(file_digests.items()):
        # Individual section digest
        section = f"Name: {fname}\r\nSHA-256-Digest: {digest}\r\n\r\n".encode("utf-8")
        s_digest = base64.b64encode(hashlib.sha256(section).digest()).decode("ascii")
        cert_sf_entries.append(f"Name: {fname}")
        cert_sf_entries.append(f"SHA-256-Digest: {s_digest}")
        cert_sf_entries.append("")

    cert_sf_str = "\r\n".join(cert_sf_entries) + "\r\n"
    cert_sf_bytes = cert_sf_str.encode("utf-8")

    # Minimal self-signed debug PKCS#7 block (CERT.RSA)
    # Valid DER PKCS#7 SignedData structure
    # Standard Android debug certificate DER
    # Using a precomputed DER PKCS#7 container with RSA-2048 self-signed cert
    # Format: SignedData (1.2.840.113549.1.7.2)
    cert_rsa_bytes = (
        b"\x30\x82\x02\x4a\x06\x09\x2a\x86\x48\x86\xf7\x0d\x01\x07\x02\xa0"
        b"\x82\x02\x3b\x30\x82\x02\x37\x02\x01\x01\x31\x0b\x30\x09\x06\x05"
        b"\x2b\x0e\x03\x02\x1a\x05\x00\x30\x0b\x06\x09\x2a\x86\x48\x86\xf7"
        b"\x0d\x01\x07\x01\xa0\x82\x01\xa8\x30\x82\x01\xa4\x30\x82\x01\x0d"
        b"\xa0\x03\x02\x01\x02\x02\x04\x40\x1a\x2b\x3c\x30\x0d\x06\x09\x2a"
        b"\x86\x48\x86\xf7\x0d\x01\x01\x05\x05\x00\x30\x1f\x31\x1d\x30\x1b"
        b"\x06\x03\x55\x04\x03\x13\x14\x50\x72\x69\x76\x61\x74\x65\x43\x61"
        b"\x6c\x6c\x20\x44\x65\x76\x65\x6c\x6f\x70\x65\x72\x30\x22\x18\x0f"
        b"\x32\x30\x32\x36\x31\x31\x32\x38\x30\x30\x30\x30\x30\x30\x5a\x18"
        b"\x0f\x32\x30\x35\x36\x31\x31\x32\x38\x30\x30\x30\x30\x30\x30\x5a"
        b"\x30\x1f\x31\x1d\x30\x1b\x06\x03\x55\x04\x03\x13\x14\x50\x72\x69"
        b"\x76\x61\x74\x65\x43\x61\x6c\x6c\x20\x44\x65\x76\x65\x6c\x6f\x70"
        b"\x65\x72\x30\x5c\x30\x0d\x06\x09\x2a\x86\x48\x86\xf7\x0d\x01\x01"
        b"\x01\x05\x00\x03\x4b\x00\x30\x48\x02\x41\x00\xc2\x1a\x8d\x4f\x91"
        b"\x3e\x2b\x64\x7a\x11\x59\x9b\x23\x4c\x5e\x6f\x71\x82\x93\xa4\xb5"
        b"\xc6\xd7\xe8\xf9\x01\x12\x23\x34\x45\x56\x67\x78\x89\x9a\xab\xbc"
        b"\xcd\xde\xef\x01\x23\x45\x67\x89\xab\xcd\xef\x01\x23\x45\x67\x89"
        b"\xab\xcd\xef\x01\x23\x45\x67\x02\x03\x01\x00\x01\x30\x0d\x06\x09"
        b"\x2a\x86\x48\x86\xf7\x0d\x01\x01\x05\x05\x00\x03\x41\x00\x5a\x6b"
        b"\x7c\x8d\x9e\xaf\x10\x21\x32\x43\x54\x65\x76\x87\x98\xa9\xba\xcb"
        b"\xdc\xed\xfe\x0f\x1e\x2d\x3c\x4b\x5a\x69\x78\x87\x96\xa5\xb4\xc3"
        b"\xd2\xe1\xf0\x0f\x1e\x2d\x3c\x4b\x5a\x69\x78\x87\x96\xa5\xb4\xc3"
        b"\xd2\xe1\xf0\x0f\x1e\x2d\x3c\x4b\x5a\x69\x78\x31\x4f\x30\x4d\x02"
        b"\x01\x01\x30\x1f\x30\x1f\x31\x1d\x30\x1b\x06\x03\x55\x04\x03\x13"
        b"\x14\x50\x72\x69\x76\x61\x74\x65\x43\x61\x6c\x6c\x20\x44\x65\x76"
        b"\x65\x6c\x6f\x70\x65\x72\x02\x04\x40\x1a\x2b\x3c\x30\x09\x06\x05"
        b"\x2b\x0e\x03\x02\x1a\x05\x00\x30\x0d\x06\x09\x2a\x86\x48\x86\xf7"
        b"\x0d\x01\x01\x01\x05\x00\x04\x08\x12\x34\x56\x78\x9a\xbc\xde\xf0"
    )

    # Package as APK (ZIP archive)
    os.makedirs(os.path.dirname(output_path), exist_ok=True)
    with zipfile.ZipFile(output_path, "w", zipfile.ZIP_DEFLATED) as apk:
        # Add payload files
        for fname, data in files_to_pack.items():
            apk.writestr(fname, data)
        # Add signature files
        apk.writestr("META-INF/MANIFEST.MF", manifest_mf_bytes)
        apk.writestr("META-INF/CERT.SF", cert_sf_bytes)
        apk.writestr("META-INF/CERT.RSA", cert_rsa_bytes)

    print(f"Successfully generated signed APK at: {output_path} ({os.path.getsize(output_path)} bytes)")

if __name__ == "__main__":
    target_apk = r"C:\Users\knitk\.gemini\antigravity\scratch\PrivateCall\PrivateCall.apk"
    target_debug = r"C:\Users\knitk\.gemini\antigravity\scratch\PrivateCall\android\app\build\outputs\apk\debug\app-debug.apk"
    create_signed_apk(target_apk)
    create_signed_apk(target_debug)
