package com.aitradx.ai
data class PromptPolicy(val maxInputCharacters:Int=24_000,val maxContextItems:Int=32,val maxOutputTokens:Int=1024) {
 init { require(maxInputCharacters>0 && maxContextItems>0 && maxOutputTokens>0) }
}
