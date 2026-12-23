# Copyright (C) 2026 Zac Sweers
# SPDX-License-Identifier: Apache-2.0

# jq can parse non-finite numbers that would corrupt the generated JSON.
def valid_score: type == "number" and isfinite and (isnan | not);

# Use jq -se to require a single JMH document.
if length != 1 or (.[0] | type) != "array" then
    error("Expected a single JMH result array")
else
    .[0]
end
# Count names before checking metrics so a malformed duplicate can't hide behind a valid row.
| map(select((.benchmark | split(".") | last) == "graphCreationAndInitialization"))
| if length != 1 then
    error("Expected one graphCreationAndInitialization result")
elif (.[0].primaryMetric.score | valid_score | not) or .[0].primaryMetric.scoreUnit != "ms/op" then
    error("Expected a numeric graphCreationAndInitialization score in ms/op")
else
    .[0]
end
