package com.shizhang.ledger.ui

/**
 * W14：选票点击后「唰」成整屏幕布的过渡数据。
 * x/y/w/h 是票根在窗口根坐标系（boundsInRoot）里的像素矩形；为 0 时由界面回退到屏幕中部的默认矩形。
 */
data class PickCurtain(
    val color: Long,
    val name: String,
    val english: String,
    val rateLabel: String,
    val subtitle: String,
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f,
)