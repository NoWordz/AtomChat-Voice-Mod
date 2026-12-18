import json
from pathlib import Path
from tempfile import TemporaryDirectory
from types import SimpleNamespace
import unittest
from unittest.mock import patch
from zipfile import ZipFile

import publish_curseforge as cf


class PublishCurseForgeTest(unittest.TestCase):
    def test_selects_release_jars_and_keeps_minecraft_targets_separate(self):
        names = [
            "AtomChat-Voice-Fabric-26.2-v1.0.0.jar",
            "AtomChat-Voice-Fabric-1.21.1-v1.0.0.jar",
            "AtomChat-Voice-Fabric-1.21.1-v0.8.0.jar",
            "AtomChat-Voice-Fabric-26.2-v1.0.0-sources.jar",
            "AtomChat-Voice-Fabric-26.2-server-candidate-v1.0.0.jar",
        ]
        selected = cf.select_assets("v1.0.0", [{"name": name} for name in names])
        self.assertEqual([item.target for item in selected], ["1.21.1-fabric", "26.2-fabric"])

    def test_rejects_two_installers_for_the_same_target(self):
        items = [{"name": "atomchat-voice-Forge-1.20.1-v0.8.0.jar"},
                 {"name": "AtomChat-Voice-Forge-1.20.1-v0.8.0.jar"}]
        with self.assertRaisesRegex(ValueError, "1.20.1-forge"):
            cf.select_assets("v0.8.0", items)

    def test_voice_requires_atomchat(self):
        asset, = cf.select_assets("v1.0.0", [
            {"name": "AtomChat-Voice-Fabric-26.3-v1.0.0.jar"}])
        with TemporaryDirectory() as directory:
            jar = Path(directory) / asset.name
            with ZipFile(jar, "w") as archive:
                archive.writestr("fabric.mod.json", json.dumps({
                    "id": "atomchatvoice", "version": "1.0.0", "environment": "*",
                    "depends": {"fabricloader": ">=0.19.3", "minecraft": "26.3", "atomchat": ">=1.2.3"},
                }))
            self.assertEqual(cf.verify_jar(jar, asset.tag, asset.target), asset)
            payload = cf.metadata(asset, jar, "Release notes")
        self.assertEqual(payload["displayName"], "Fabric-v1.0.0")
        self.assertEqual(payload["releaseType"], "release")
        self.assertEqual(payload["gameVersionNames"], ["26.3", "Fabric", "Client", "Server"])
        self.assertEqual(payload["relations"]["projects"], [
            {"slug": "atomchat", "projectID": 1681271, "type": "requiredDependency"},
        ])

    def test_resolves_minecraft_versions_in_the_correct_category(self):
        types = [{"id": 615, "slug": "addons"}, {"id": 83806, "slug": "minecraft-26-1"},
                 {"id": 68441, "slug": "modloader"}, {"id": 75208, "slug": "environment"}]
        versions = [
            {"name": "26.1.2", "gameVersionTypeID": 615, "id": 16130},
            {"name": "26.1.2", "gameVersionTypeID": 83806, "id": 16082},
            {"name": "Fabric", "gameVersionTypeID": 68441, "id": 7499},
            {"name": "Client", "gameVersionTypeID": 75208, "id": 9638},
        ]
        self.assertEqual(cf.version_ids(["26.1.2", "Fabric", "Client"], types, versions),
                         [16082, 7499, 9638])
        with self.assertRaisesRegex(ValueError, "Server"):
            cf.version_ids(["26.1.2", "Fabric", "Client", "Server"], types, versions)

    def test_reuses_english_sections_of_a_supplemented_release(self):
        body = "## v0.8.0\n\n中文\n\n----\n\n**Added**\n\n- First change\n\n" \
               "## Fabric 补发\n\n中文\n\n----\n\n- Second change\n"
        self.assertEqual(cf.store_changelog(body), "**Added**\n\n- First change\n\n- Second change")

    def test_rejects_a_release_without_an_english_store_changelog(self):
        with self.assertRaisesRegex(ValueError, "English"):
            cf.store_changelog("## v1.2.3\n\n- 仅有中文说明")

    @patch.dict(cf.os.environ, CURSEFORGE_PROJECT_ID="12345")
    def test_retry_uses_the_receipt_for_an_upload_still_under_review(self):
        asset, = cf.select_assets("v0.8.0", [
            {"name": "AtomChat-Voice-Fabric-26.3-v0.8.0.jar"}])
        payload = {"displayName": "Fabric-v0.8.0", "gameVersionNames": ["26.3", "Fabric", "Client"],
                   "relations": {"projects": []}}
        with TemporaryDirectory() as directory:
            root = Path(directory)
            plan = [(asset, root / asset.name, "package-hash", payload)]
            receipt = root / "receipt.json"
            with (patch.object(cf, "fetch_json", side_effect=[[], [], {"data": None}] * 2),
                  patch.object(cf, "version_ids", return_value=[17045, 7499, 9638]),
                  patch.object(cf, "public_files", return_value=[]),
                  patch.object(cf, "upload", return_value=12000) as send,
                  patch.object(cf, "report")):
                cf.publish(plan, "fake-token", 0, receipt)
                cf.publish(plan, "fake-token", 0, receipt)
            self.assertEqual(send.call_count, 1)
            self.assertNotIn("relations", send.call_args.args[2])
            self.assertIn("12000", receipt.read_text(encoding="utf-8"))

    def test_missing_platform_stops_before_any_jar_download(self):

        release = {"isDraft": False, "isPrerelease": False, "assets": [
            {"name": "AtomChat-Voice-Fabric-26.3-v1.0.0.jar", "digest": "sha256:example"}]}
        args = SimpleNamespace(tag="v1.0.0", target="all")
        with (TemporaryDirectory() as directory,
              patch.object(cf.subprocess, "check_output", return_value=json.dumps(release)),
              patch.object(cf.subprocess, "run") as download):
            with self.assertRaisesRegex(ValueError, "1.20.1-fabric"):
                cf.release_plans(args, Path(directory))
            download.assert_not_called()

    def test_public_files_reads_next_page(self):
        records = [{"id": number} for number in range(51)]
        with patch.object(cf, "fetch_json", side_effect=[
            {"data": records[:50], "pagination": {"totalCount": 51}},
            {"data": records[50:], "pagination": {"totalCount": 51}},
        ]) as fetch:
            self.assertEqual(list(cf.public_files(1790947)), records)
            self.assertIn("pageIndex=1", fetch.call_args.args[0])

    def test_no_project_no_network(self):
        for value in ("", "UNSET", "0", "1681271", "1790947", "12x"):
            with (patch.dict(cf.os.environ, CURSEFORGE_PROJECT_ID=value),
                  patch.object(cf, "fetch_json") as fetch):
                with self.assertRaisesRegex(ValueError, "CURSEFORGE_PROJECT_ID"):
                    cf.publish([], "fake-token", 0, None)
                fetch.assert_not_called()


    def test_prerelease_stops_before_download(self):
        args = SimpleNamespace(tag="v0.3.0", target="all")
        with (patch.object(cf.subprocess, "check_output", return_value=json.dumps(
                {"isDraft": False, "isPrerelease": True})),
              patch.object(cf.subprocess, "run") as download):
            with self.assertRaisesRegex(ValueError, "prerelease"):
                cf.release_plans(args, Path("."))
            download.assert_not_called()

    @patch.dict(cf.os.environ, CURSEFORGE_PROJECT_ID="12345")
    def test_unknown_upload_blocks_retry_and_project_change(self):
        asset, = cf.select_assets("v0.3.0", [{"name": "AtomChat-Voice-Fabric-26.3-v0.3.0.jar"}])
        with (TemporaryDirectory() as directory,
              patch.object(cf, "fetch_json", return_value=[]),
              patch.object(cf, "public_files", return_value=[]),
              patch.object(cf, "version_ids", return_value=[1, 2, 3, 4]),
              patch.object(cf, "upload", side_effect=TimeoutError) as send):
            receipt = Path(directory) / "receipt.json"
            plan = [(asset, Path(directory) / asset.name, "hash",
                     {"gameVersionNames": [], "relations": {"projects": []}})]
            with self.assertRaises(TimeoutError):
                cf.publish(plan, "fake", 0, receipt)
            with self.assertRaisesRegex(ValueError, "unknown"):
                cf.publish(plan, "fake", 0, receipt)
            with patch.dict(cf.os.environ, CURSEFORGE_PROJECT_ID="12346"):
                with self.assertRaisesRegex(ValueError, "receipt"):
                    cf.publish(plan, "fake", 0, receipt)
            self.assertEqual(send.call_count, 1)
