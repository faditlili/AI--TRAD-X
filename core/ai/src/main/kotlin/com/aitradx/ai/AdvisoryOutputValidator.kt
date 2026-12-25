package com.aitradx.ai
object AdvisoryOutputValidator {
 fun validate(response:AdvisoryResponse):List<String> = buildList {
  if(response.summary.isBlank()) add("empty summary")
  if(response.summary.length>12_000) add("summary exceeds limit")
  if(response.confidence !in 0.0..1.0) add("confidence outside range")
  if(response.warnings.size>64) add("too many warnings")
 }
}
