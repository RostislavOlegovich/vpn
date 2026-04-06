package com.boredbutter.vpn.data

class ApiException(
    override val message: String,
) : IllegalStateException(message)
