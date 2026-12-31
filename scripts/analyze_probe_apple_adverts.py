#!/usr/bin/env python3
"""Offline inspector for Apple manufacturer advertisements in :probe exports.

The decoder is deliberately conservative. It never resolves an RPA, derives or
prints an address, or guesses at an unknown layout. The only payload decoder is
the public Proximity Pairing layout documented by the cited upstream sources.
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Any


APPLE_COMPANY_ID = 0x004C
PRO3_MODEL_ID = 0x2720
PAIRING_TYPE = 0x07
PAIRING_LENGTH = 25


def _hex(value: Any) -> bytes | None:
    if not isinstance(value, str):
        return None
    compact = "".join(value.split())
    try:
        return bytes.fromhex(compact)
    except ValueError:
        return None


def _parse_ad_structures(raw: bytes) -> dict[str, Any]:
    """Validate complete BLE AD structures and return sanitized metadata only."""
    structures: list[dict[str, Any]] = []
    errors: list[str] = []
    cursor = 0
    while cursor < len(raw):
        length = raw[cursor]
        if length == 0:
            cursor += 1
            continue
        end = cursor + 1 + length
        if end > len(raw):
            errors.append(f"AD at offset {cursor} declares {length} value bytes past end")
            cursor = len(raw)
            break
        ad_type = raw[cursor + 1]
        value = raw[cursor + 2 : end]
        item: dict[str, Any] = {
            "offset": cursor,
            "lengthByte": length,
            "type": f"0x{ad_type:02x}",
            "valueLength": len(value),
        }
        if ad_type == 0xFF:
            if len(value) < 2:
                errors.append(f"manufacturer AD at offset {cursor} has no company ID")
            else:
                company = value[0] | (value[1] << 8)
                item["companyIdLittleEndian"] = f"0x{company:04x}"
                if company == APPLE_COMPANY_ID:
                    item["applePayloadHex"] = value[2:].hex()
        structures.append(item)
        cursor = end
    return {"valid": not errors, "structures": structures, "errors": errors}


def _parse_continuity_tlvs(payload: bytes) -> dict[str, Any]:
    """Parse the proprietary [type, data_len, data...] records."""
    messages: list[dict[str, Any]] = []
    errors: list[str] = []
    cursor = 0
    while cursor < len(payload):
        if len(payload) - cursor < 2:
            errors.append(f"TLV at offset {cursor} has no length byte")
            break
        kind = payload[cursor]
        data_length = payload[cursor + 1]
        end = cursor + 2 + data_length
        if data_length == 0:
            errors.append(f"TLV 0x{kind:02x} at offset {cursor} has zero length")
            break
        if end > len(payload):
            errors.append(
                f"TLV 0x{kind:02x} at offset {cursor} declares {data_length} bytes past end"
            )
            break
        messages.append(
            {
                "offset": cursor,
                "type": f"0x{kind:02x}",
                "declaredLength": data_length,
                "endOffset": end,
            }
        )
        cursor = end
    return {"valid": not errors, "messages": messages, "errors": errors}


def _describe_continuity_records(payload: bytes, messages: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """Describe known envelopes without assigning battery/model semantics to unsupported frames."""
    records: list[dict[str, Any]] = []
    for message in messages:
        offset = message["offset"]
        declared = message["declaredLength"]
        data = payload[offset + 2 : offset + 2 + declared]
        kind = int(message["type"], 16)
        if kind == PAIRING_TYPE:
            if declared == PAIRING_LENGTH and data[:1] == b"\x01":
                interpretation = "plaintext_proximity_status_shape"
            else:
                interpretation = "type_07_unsupported_variant_not_public_status"
        elif kind in (0x10, 0x12):
            interpretation = "continuity_envelope_not_decoded_by_reviewed_status_decoders"
        else:
            interpretation = "unknown_continuity_type_not_decoded"
        records.append(
            {
                "type": message["type"],
                "declaredLength": declared,
                "dataLength": len(data),
                "dataPrefixHex": data[:3].hex(),
                "interpretation": interpretation,
                "modelOrBatteryDecoded": False,
            }
        )
    return records


def _candidate_percent(nibble: int) -> dict[str, Any]:
    """Decode only levels on which the conservative sources agree."""
    if 0 <= nibble <= 10:
        return {"agreement": True, "percent": nibble * 10, "disconnected": False}
    if nibble == 15:
        return {"agreement": True, "percent": None, "disconnected": True}
    if 11 <= nibble <= 14:
        return {
            "agreement": False,
            "percent": None,
            "disconnected": False,
            "alternatives": [
                {"percent": 100, "sources": ["LibrePods", "CAPod"]},
                {"percent": None, "sources": ["OpenPods"]},
            ],
        }
    return {"agreement": False, "percent": None, "disconnected": False}


def _bit(value: int, index: int) -> bool:
    return bool(value & (1 << index))


def _decode_public_pairing(payload: bytes) -> dict[str, Any]:
    """Candidate decode for the 27-byte legacy public pairing frame.

    The bit layout was independently expressed from the fixed CAPod,
    LibrePods, and OpenPods references in pro3-core-feasibility.md.
    """
    status = payload[5]
    battery_byte = payload[6]
    flags_case = payload[7]
    lid_raw = payload[8]

    left_primary = _bit(status, 5)
    flipped = not left_primary
    left_nibble = (battery_byte >> 4) if flipped else (battery_byte & 0x0F)
    right_nibble = (battery_byte & 0x0F) if flipped else (battery_byte >> 4)
    flags = flags_case >> 4
    case_nibble = flags_case & 0x0F

    in_case = _bit(status, 6)
    openpods_flip = flipped
    modern_flip = flipped ^ in_case

    def in_ear_old(left: bool) -> tuple[bool, bool]:
        if left:
            return _bit(status, 3), _bit(status, 1)
        return _bit(status, 1), _bit(status, 3)

    openpods_ears = in_ear_old(openpods_flip)
    modern_ears = in_ear_old(modern_flip)

    left_charge_bit = 1 if flipped else 0
    right_charge_bit = 0 if flipped else 1

    has_case_context = _bit(status, 6) or _bit(status, 4) or _bit(status, 2)
    reliable_lid = _bit(status, 6) or _bit(status, 2)
    if not has_case_context:
        lid = "not_in_case"
    elif not reliable_lid:
        lid = "unknown"
    else:
        lid = "open" if not _bit(lid_raw, 3) else "closed"

    return {
        "classification": "pro3_public_pairing_candidate",
        "model": {
            "candidate": "AirPods Pro 3",
            "modelId": "0x2720",
            "status": "upstream_candidate_not_device_verified",
        },
        "rawFields": {
            "prefix": f"0x{payload[2]:02x}",
            "status": f"0x{status:02x}",
            "podsBattery": f"0x{battery_byte:02x}",
            "flagsAndCaseBattery": f"0x{flags_case:02x}",
            "lid": f"0x{lid_raw:02x}",
            "color": f"0x{payload[9]:02x}",
        },
        "primaryMicrophone": "left" if left_primary else "right",
        "batteryNibbles": {
            "left": left_nibble,
            "right": right_nibble,
            "case": case_nibble,
        },
        "batteryCandidates": {
            "left": _candidate_percent(left_nibble),
            "right": _candidate_percent(right_nibble),
            "case": _candidate_percent(case_nibble),
        },
        "chargingCandidates": {
            "left": _bit(flags, left_charge_bit),
            "right": _bit(flags, right_charge_bit),
            "case": _bit(flags, 2),
        },
        "inEarCandidates": {
            "modernConsensus": {
                "sources": ["LibrePods", "CAPod"],
                "left": modern_ears[0],
                "right": modern_ears[1],
            },
            "openPodsLegacy": {
                "sources": ["OpenPods"],
                "left": openpods_ears[0],
                "right": openpods_ears[1],
            },
            "agreement": modern_ears == openpods_ears,
        },
        "lidCandidate": {"value": lid, "reliable": reliable_lid or not has_case_context},
    }


def analyze_event(event: dict[str, Any]) -> dict[str, Any]:
    data = event.get("data")
    if not isinstance(data, dict):
        data = {}
    field_bytes = _hex(data.get("appleManufacturerDataHex"))
    payload = _hex(data.get("appleManufacturerPayloadHex"))
    field_issues: list[str] = []

    if payload is None and field_bytes is not None and field_bytes[:2] == b"\x4c\x00":
        payload = field_bytes[2:]
        field_issues.append("payload was derived from appleManufacturerDataHex")
    if field_bytes is not None:
        if field_bytes[:2] != b"\x4c\x00":
            field_issues.append("appleManufacturerDataHex does not start with little-endian 0x004c")
        if payload is not None and field_bytes != b"\x4c\x00" + payload:
            field_issues.append("manufacturer field and payload bytes disagree")
    if not isinstance(data.get("appleManufacturerDataHex"), str):
        field_issues.append("appleManufacturerDataHex is missing or not hexadecimal")
    if not isinstance(data.get("appleManufacturerPayloadHex"), str):
        field_issues.append("appleManufacturerPayloadHex is missing or not hexadecimal")
    if payload is not None:
        if data.get("appleManufacturerPayloadLength") != len(payload):
            field_issues.append("appleManufacturerPayloadLength disagrees with payload hex")
        if data.get("appleManufacturerRawLength") != len(payload) + 2:
            field_issues.append("appleManufacturerRawLength disagrees with payload hex")

    ad_hex = _hex(data.get("appleManufacturerAdStructureHex"))
    if ad_hex:
        standalone = _parse_ad_structures(ad_hex)
        if not standalone["valid"] or len(standalone["structures"]) != 1:
            field_issues.append("appleManufacturerAdStructureHex is not one valid AD structure")
        elif payload is not None:
            structure = standalone["structures"][0]
            if structure.get("type") != "0xff" or structure.get("applePayloadHex") != payload.hex():
                field_issues.append("AD structure and exported Apple payload disagree")

    raw_scan = _hex(data.get("rawScanRecordHex"))
    ad = _parse_ad_structures(raw_scan) if raw_scan else {
        "valid": True,
        "structures": [],
        "errors": [],
        "note": "raw scan record absent; fallback manufacturer field only",
    }

    result: dict[str, Any] = {
        "seq": event.get("seq"),
        "alias": data.get("addressAlias"),
        "observedUtc": data.get("observedUtc"),
        "observedMonotonicNanos": data.get("observedMonotonicNanos"),
        "rssiDbm": data.get("rssiDbm"),
        "addressType": data.get("addressType"),
        "raw": {
            "appleManufacturerDataHex": data.get("appleManufacturerDataHex"),
            "appleManufacturerPayloadHex": payload.hex() if payload is not None else None,
            "appleManufacturerAdStructureHex": data.get("appleManufacturerAdStructureHex"),
        },
        "fieldIssues": field_issues,
        "adValidation": ad,
    }
    if payload is None:
        result.update(
            {
                "classification": "invalid_or_missing_payload",
                "candidates": None,
            }
        )
        return result

    continuity = _parse_continuity_tlvs(payload)
    result["continuityTlv"] = continuity
    observations = _describe_continuity_records(payload, continuity["messages"])
    result["continuityObservations"] = observations
    is_pro3_shape = (
        len(payload) == 27
        and continuity["valid"]
        and len(continuity["messages"]) == 1
        and payload[0] == PAIRING_TYPE
        and payload[1] == PAIRING_LENGTH
        and payload[2] == 0x01
        and ((payload[3] << 8) | payload[4]) == PRO3_MODEL_ID
    )
    if is_pro3_shape and ad["valid"] and not field_issues:
        result.update(_decode_public_pairing(payload))
    else:
        has_unsupported_continuity = continuity["valid"] and any(
            item["interpretation"] != "plaintext_proximity_status_shape"
            for item in observations
        )
        result["classification"] = (
            "unsupported_continuity_record_only"
            if has_unsupported_continuity and ad["valid"] and not field_issues
            else "unknown_structure_only"
        )
        result["candidates"] = None
        reasons: list[str] = []
        if len(payload) != 27:
            reasons.append("payload is not 27 bytes")
        if not continuity["valid"]:
            reasons.append("Apple continuity TLV is malformed")
        if not ad["valid"] or field_issues:
            reasons.append("AD/export consistency checks did not pass")
        if len(payload) >= 2 and not (payload[0] == PAIRING_TYPE and payload[1] == PAIRING_LENGTH):
            reasons.append("continuity header is not 07/19")
        has_plaintext_header = len(payload) >= 5 and payload[0] == PAIRING_TYPE and payload[1] == PAIRING_LENGTH and payload[2] == 0x01
        if has_plaintext_header and ((payload[3] << 8) | payload[4]) != PRO3_MODEL_ID:
            reasons.append("model ID is not the Pro 3 candidate 0x2720")
        result["structureNotes"] = reasons
    return result


def analyze_export(document: dict[str, Any]) -> dict[str, Any]:
    events = document.get("events")
    if not isinstance(events, list):
        raise ValueError("probe export has no events array")
    scans = [e for e in events if isinstance(e, dict) and e.get("type") == "scan_result"]
    apple_events = [
        e
        for e in scans
        if isinstance(e.get("data"), dict)
        and (
            e["data"].get("appleManufacturerPresent") is True
            or e["data"].get("appleManufacturerPayloadHex") is not None
        )
    ]
    samples = [analyze_event(e) for e in apple_events]
    pro3_count = sum(s.get("classification") == "pro3_public_pairing_candidate" for s in samples)
    if not samples:
        message = "无样本：导出中没有 Apple 0x004C 厂商广播样本。"
    elif pro3_count:
        message = f"发现 {pro3_count} 条 Pro 3 候选样本；仍需与 Apple 真值和原始抓包核对。"
    else:
        message = "存在 Apple 广播，但没有同时满足结构和 Pro 3 型号条件的候选样本。"
    return {
        "schemaVersion": document.get("schemaVersion"),
        "runId": document.get("run", {}).get("id") if isinstance(document.get("run"), dict) else None,
        "summary": {
            "scanResultCount": len(scans),
            "appleSampleCount": len(samples),
            "pro3CandidateSampleCount": pro3_count,
            "message": message,
        },
        "samples": samples,
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("export", type=Path, help="path to a :probe lilt.probe.export/1 JSON file")
    parser.add_argument("--pretty", action="store_true", help="pretty-print JSON")
    args = parser.parse_args(argv)
    try:
        with args.export.open("r", encoding="utf-8") as handle:
            document = json.load(handle)
        report = analyze_export(document)
    except (OSError, ValueError, json.JSONDecodeError) as exc:
        print(f"analyze_probe_apple_adverts: {exc}", file=sys.stderr)
        return 2
    print(json.dumps(report, ensure_ascii=False, indent=2 if args.pretty else None))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
