package com.adishura.octavia.data

/** Text length limits, kept in one place so every screen uses the same values. */

/** Longest release notes accepted (GitHub's limit is 125,000 characters). */
const val MAX_NOTES = 125_000

/** Longest tag or branch name typed into the release form. */
const val MAX_REF = 100

/** Longest release title typed into the release form. */
const val MAX_TITLE = 200

/** Longest title taken from the first "# heading" of imported notes. */
const val MAX_IMPORTED_TITLE = 120

/** Longest search query (GitHub search rejects queries over 256 characters). */
const val MAX_QUERY = 256
