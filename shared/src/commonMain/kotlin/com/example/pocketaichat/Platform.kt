package com.example.pocketaichat

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform