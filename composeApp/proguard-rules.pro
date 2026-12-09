# R8 rules for the release build, on top of proguard-android-optimize.txt.
#
# Deliberately short. kotlinx.serialization, Room and Ktor ship their own consumer rules inside
# their artifacts, and Koin's DSL resolves by type without reflection, so none of them need rules
# here. Copying their rules in only stops R8 shrinking what it safely could. Add a rule below only
# when a release build or a release run proves it is needed, with a comment saying what failed.
