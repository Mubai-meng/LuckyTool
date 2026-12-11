package com.luckyzyx.luckytool.hook.scopes.themestore

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.intercept
import com.highcapable.yukihookapi.extension.kavaref.toClassOrNull
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker

object UnlockThemeStoreVip : YukiBaseHooker() {
    override fun onHook() {
        //Source VipUserDto
        "com.oppo.cdo.card.theme.dto.vip.VipUserDto".toClassOrNull()?.resolve()?.apply {
            firstMethodOrNull { name = "getVipStatus" }?.intercept { 1 }
            firstMethodOrNull { name = "getVipDays" }?.intercept { 999 }
        }

        //Source WeatherPageResponseDto
        "com.oppo.cdo.card.theme.dto.page.WeatherPageResponseDto".toClassOrNull()?.resolve()
            ?.apply {
                firstMethodOrNull { name = "getVipStatus" }?.intercept { 1 }
            }

        //Source ResourceItemDto
        "com.oppo.cdo.theme.domain.dto.response.ResourceItemDto".toClassOrNull()?.resolve()?.apply {
            firstMethodOrNull { name = "getIsVip" }?.intercept { 1 }
            firstMethodOrNull { name = "getIsVipAvailable" }?.intercept { 1 }
        }

        //Source PublishProductItemDto
        "com.oppo.cdo.theme.domain.dto.response.PublishProductItemDto".toClassOrNull()?.resolve()
            ?.apply {
                firstMethodOrNull { name = "getPrice" }?.intercept { 0.0 }
                firstMethodOrNull { name = "getIsVipAvailable" }?.intercept { 1 }
            }

        //Source SplashDto
        "com.oppo.cdo.card.theme.dto.SplashDto".toClassOrNull()?.resolve()?.apply {
            firstMethodOrNull { name = "getAdData" }?.intercept { null }
            firstMethodOrNull { name = "getShowTime" }?.intercept { 1 }
            firstMethodOrNull { name = "getIsSkip" }?.intercept { true }
        }

        //Source ThemeTrialExpireReceiver
        "com.nearme.themespace.trial.ThemeTrialExpireReceiver".toClassOrNull()?.resolve()?.apply {
            firstMethodOrNull { name = "onReceive" }?.intercept { null }
        }
    }
}