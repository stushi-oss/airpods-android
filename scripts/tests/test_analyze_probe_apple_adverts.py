#!/usr/bin/env python3

from __future__ import annotations

import importlib.util
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts" / "analyze_probe_apple_adverts.py"
spec = importlib.util.spec_from_file_location("apple_advert_analyzer", SCRIPT)
assert spec and spec.loader
analyzer = importlib.util.module_from_spec(spec)
spec.loader.exec_module(analyzer)


# Fixed public fixture from d4rken-org/capod AirPodsPro3Test at
# 60e560366443eb527559e85c80b90653d71e7bcc. It contains no MAC, key, or serial.
CAPOD_PRO3_PUBLIC = bytes.fromhex(
    "07 19 01 27 20 0B 99 8F 11 00 05 43 A8 85 17 07 FF 41 62 2C FE 5E 20 08 1A 52 40"
)

# Fixed owner-phone samples transcribed byte-for-byte from the two screenshots in
# docs/validation/owner-probe-2026-12-31/. They contain no MAC, key, or serial.
# Names describe the observed BLE/Continuity envelope, not the headphone model.
OWNER_SCREENSHOT_SAMPLES = (
    (
        "A6",
        212,
        -69,
        "2026-12-31T05:13:18.925920Z",
        "12 02 00 02",
        "0x12",
        2,
        "continuity_envelope_not_decoded_by_reviewed_status_decoders",
    ),
    (
        "A3",
        211,
        -53,
        "2026-12-31T05:13:18.874991Z",
        "10 07 3a 1f 4c b1 2e 8a 68",
        "0x10",
        7,
        "continuity_envelope_not_decoded_by_reviewed_status_decoders",
    ),
    (
        "A9",
        210,
        -34,
        "2026-12-31T05:13:18.844620Z",
        "10 05 4f 1c 35 81 7b",
        "0x10",
        5,
        "continuity_envelope_not_decoded_by_reviewed_status_decoders",
    ),
    (
        "A1",
        208,
        -19,
        "2026-12-31T05:13:12.835236Z",
        "07 11 06 a0 96 87 23 1e ab 62 92 56 dd 2f d9 90 18 c1 13",
        "0x07",
        17,
        "type_07_unsupported_variant_not_public_status",
    ),
)


def make_scan_event(payload: bytes, *, raw_scan: bytes | None = None, seq: int = 1) -> dict:
    manufacturer = b"\x4c\x00" + payload
    ad = bytes([len(manufacturer) + 1, 0xFF]) + manufacturer
    scan = ad if raw_scan is None else raw_scan
    return {
        "seq": seq,
        "type": "scan_result",
        "data": {
            "addressAlias": "A1",
            "observedUtc": "2026-12-31T00:00:00Z",
            "observedMonotonicNanos": 123,
            "rssiDbm": -42,
            "addressType": "random",
            "appleManufacturerPresent": True,
            "appleManufacturerDataHex": manufacturer.hex(),
            "appleManufacturerPayloadHex": payload.hex(),
            "appleManufacturerRawLength": len(manufacturer),
            "appleManufacturerPayloadLength": len(payload),
            "appleManufacturerAdStructureHex": ad.hex(),
            "rawScanRecordHex": scan.hex(),
        },
    }


class AnalyzerTests(unittest.TestCase):
    def test_public_fixed_pro3_fixture(self) -> None:
        result = analyzer.analyze_event(make_scan_event(CAPOD_PRO3_PUBLIC))
        self.assertEqual(result["classification"], "pro3_public_pairing_candidate")
        self.assertEqual(result["model"]["modelId"], "0x2720")
        self.assertEqual(result["primaryMicrophone"], "right")
        self.assertEqual(result["batteryCandidates"]["left"]["percent"], 90)
        self.assertEqual(result["batteryCandidates"]["right"]["percent"], 90)
        self.assertTrue(result["batteryCandidates"]["case"]["disconnected"])
        self.assertEqual(result["lidCandidate"]["value"], "not_in_case")
        self.assertTrue(result["inEarCandidates"]["agreement"])
        self.assertEqual(result["raw"]["appleManufacturerPayloadHex"], CAPOD_PRO3_PUBLIC.hex())

    def test_owner_screenshot_samples_are_unknown_structure_only(self) -> None:
        for alias, seq, rssi, observed, hex_value, kind, length, interpretation in OWNER_SCREENSHOT_SAMPLES:
            with self.subTest(alias=alias, kind=kind):
                payload = bytes.fromhex(hex_value)
                event = make_scan_event(payload, seq=seq)
                event["data"].update(
                    {
                        "addressAlias": alias,
                        "rssiDbm": rssi,
                        "observedUtc": observed,
                        "addressType": "random",
                    }
                )
                result = analyzer.analyze_event(event)
                self.assertEqual(result["classification"], "unsupported_continuity_record_only")
                self.assertIsNone(result["candidates"])
                self.assertTrue(result["continuityTlv"]["valid"])
                self.assertEqual(result["continuityTlv"]["messages"][0]["type"], kind)
                self.assertEqual(result["continuityTlv"]["messages"][0]["declaredLength"], length)
                observation = result["continuityObservations"][0]
                self.assertEqual(observation["interpretation"], interpretation)
                self.assertFalse(observation["modelOrBatteryDecoded"])
                self.assertEqual(result["raw"]["appleManufacturerPayloadHex"], hex_value.replace(" ", ""))

    def test_strongest_rssi_does_not_assign_a_model(self) -> None:
        alias, seq, rssi, observed, hex_value, _, _, _ = OWNER_SCREENSHOT_SAMPLES[-1]
        event = make_scan_event(bytes.fromhex(hex_value), seq=seq)
        event["data"].update({"addressAlias": alias, "rssiDbm": rssi, "observedUtc": observed})
        result = analyzer.analyze_event(event)
        self.assertIsNone(result["candidates"])
        self.assertNotIn("model", result)
        self.assertNotIn("batteryCandidates", result)

    def test_unknown_model_is_structure_only(self) -> None:
        payload = bytearray(CAPOD_PRO3_PUBLIC)
        payload[3:5] = bytes.fromhex("99 99")
        result = analyzer.analyze_event(make_scan_event(bytes(payload)))
        self.assertEqual(result["classification"], "unknown_structure_only")
        self.assertIsNone(result["candidates"])
        self.assertIn("model ID is not the Pro 3 candidate 0x2720", result["structureNotes"])

    def test_synthetic_boundary_flip_ears_charging_and_ambiguous_nibble(self) -> None:
        payload = bytearray(CAPOD_PRO3_PUBLIC)
        payload[5] = 0x22  # left primary, not in case, no ear bits
        payload[6] = 0xBB  # both nibbles in the disputed 0xb..0xe range
        payload[7] = 0x21  # only right charging per primary-left layout; case 10%
        result = analyzer.analyze_event(make_scan_event(bytes(payload)))
        self.assertEqual(result["primaryMicrophone"], "left")
        self.assertTrue(result["chargingCandidates"]["right"])
        self.assertFalse(result["chargingCandidates"]["left"])
        self.assertEqual(result["batteryCandidates"]["case"]["percent"], 10)
        self.assertFalse(result["batteryCandidates"]["left"]["agreement"])
        self.assertIsNone(result["batteryCandidates"]["left"]["percent"])

    def test_synthetic_in_case_mapping_exposes_source_disagreement(self) -> None:
        payload = bytearray(CAPOD_PRO3_PUBLIC)
        payload[5] = 0x49  # right primary; this pod reports itself in case, right-ear bit only
        payload[8] = 0x31  # reliable open
        result = analyzer.analyze_event(make_scan_event(bytes(payload)))
        self.assertFalse(result["inEarCandidates"]["agreement"])
        self.assertEqual(result["lidCandidate"]["value"], "open")

    def test_malformed_tlv_is_not_decoded(self) -> None:
        result = analyzer.analyze_event(make_scan_event(CAPOD_PRO3_PUBLIC[:-1]))
        self.assertEqual(result["classification"], "unknown_structure_only")
        self.assertIsNone(result["candidates"])
        self.assertFalse(result["continuityTlv"]["valid"])

    def test_malformed_ad_is_not_decoded(self) -> None:
        manufacturer = b"\x4c\x00" + CAPOD_PRO3_PUBLIC
        good_ad = bytes([len(manufacturer) + 1, 0xFF]) + manufacturer
        result = analyzer.analyze_event(
            make_scan_event(CAPOD_PRO3_PUBLIC, raw_scan=good_ad[:-1])
        )
        self.assertEqual(result["classification"], "unknown_structure_only")
        self.assertFalse(result["adValidation"]["valid"])

    def test_avd_export_reports_no_samples(self) -> None:
        avd = ROOT / "docs" / "validation" / "probe-v1" / "avd-export.json"
        report = analyzer.analyze_export(json.loads(avd.read_text(encoding="utf-8")))
        self.assertEqual(report["summary"]["scanResultCount"], 0)
        self.assertEqual(report["summary"]["appleSampleCount"], 0)
        self.assertIn("无样本", report["summary"]["message"])
        self.assertEqual(report["samples"], [])

    def test_cli_avd_smoke(self) -> None:
        avd = ROOT / "docs" / "validation" / "probe-v1" / "avd-export.json"
        completed = subprocess.run(
            [sys.executable, str(SCRIPT), str(avd)],
            check=True,
            text=True,
            capture_output=True,
        )
        report = json.loads(completed.stdout)
        self.assertIn("无样本", report["summary"]["message"])

    def test_cli_rejects_invalid_json(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "bad.json"
            path.write_text("not json", encoding="utf-8")
            completed = subprocess.run(
                [sys.executable, str(SCRIPT), str(path)],
                text=True,
                capture_output=True,
            )
        self.assertEqual(completed.returncode, 2)
        self.assertIn("analyze_probe_apple_adverts", completed.stderr)


if __name__ == "__main__":
    unittest.main()
