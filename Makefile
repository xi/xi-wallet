build/outputs/apk/release/xi-wallet-release.apk: $(shell find src/ -type f) .keystore
	./gradlew assembleRelease

.keystore:
	keytool -genkey -keystore .keystore -keyalg RSA -keysize 2048 -validity 10000 -alias app -dname "cn=Unknown, ou=Unknown, o=Unknown, c=Unknown" -storepass CHANGEME -keypass CHANGEME

.PHONY: install
install:
	adb install build/outputs/apk/release/xi-wallet-release.apk

.PHONY: clean
clean:
	rm -rf build/
