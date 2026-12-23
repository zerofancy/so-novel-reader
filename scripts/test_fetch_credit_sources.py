import importlib.util
from pathlib import Path
import tempfile
import unittest
from unittest.mock import MagicMock, patch

SPEC = importlib.util.spec_from_file_location('sources', Path(__file__).with_name('fetch_credit_sources.py'))
sources = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(sources)


class CreditSourceRepositoryTest(unittest.TestCase):
    def test_exact_version_repository_routing(self):
        cases = (
            ('com.github.zerofancy.updater-suite:kmp-updater-android:v0.6.0',
             'https://jitpack.io/com/github/zerofancy/updater-suite/'
             'kmp-updater-android/v0.6.0/kmp-updater-android-v0.6.0-sources.jar'),
            ('androidx.core:core:1.20.0',
             'https://dl.google.com/dl/android/maven2/androidx/core/core/1.20.0/core-1.20.0-sources.jar'),
            ('io.ktor:ktor-client-core-jvm:3.6.3',
             'https://repo.maven.apache.org/maven2/io/ktor/ktor-client-core-jvm/'
             '3.6.3/ktor-client-core-jvm-3.6.3-sources.jar'),
        )
        for coordinate, url in cases:
            with self.subTest(coordinate=coordinate), tempfile.TemporaryDirectory() as directory:
                response = MagicMock()
                response.__enter__.return_value.read.return_value = b'PK source archive'
                with patch.object(sources, 'DESTINATION', Path(directory)), \
                        patch.object(sources.urllib.request, 'urlopen', return_value=response) as fetch:
                    self.assertEqual(sources.fetch({'coordinate': coordinate}), (coordinate, 'downloaded'))
                    fetch.assert_called_once_with(url, timeout=30)
                    target = next(Path(directory).glob('*/*.jar'))
                    self.assertEqual(target.read_bytes(), b'PK source archive')
                    self.assertEqual(target.with_suffix('.url').read_text().strip(), url)
                    self.assertEqual(sources.fetch({'coordinate': coordinate}), (coordinate, 'cached'))
                    fetch.assert_called_once()


if __name__ == '__main__':
    unittest.main()
