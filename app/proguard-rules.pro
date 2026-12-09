# Odd One Out - R8 rules.
# The app uses no reflection-based serialization (content JSON is parsed via
# kotlinx.serialization's JsonElement tree), so no keep rules are needed for
# the game itself. Google Mobile Ads / UMP ship their own consumer rules.

# Keep line numbers for readable crash reports in Play Console (upload mapping.txt).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
