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
