package com.boredbutter.vpn

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform