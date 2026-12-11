package com.luckyzyx.luckytool.hook.scopes.games

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.intercept
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker

object RemoveSomeVipLimit : YukiBaseHooker() {
    override fun onHook() {
        //network_speed_vip -> oppo_acc

        //Source VipInfoBean -> VipInfosDTO
        //<string name="magic_voice_buy_vip_tip">开启游戏变声，尽享全部变声效果</string>
        "com.oplus.games.account.bean.VipInfoBean\$VipInfosDTO".toClass().resolve().apply {
            firstMethodOrNull { name = "getVip" }?.intercept { true }
            firstMethodOrNull { name = "getExpiredVip" }?.intercept { false }
            firstMethodOrNull { name = "getExpireTime" }?.intercept { "2999-12-31" }
            firstMethodOrNull { name = "getSign" }?.intercept { true }
        }
        //Source VipAccelearateResponse
        "com.oplus.games.account.bean.VipAccelearateResponse".toClass().resolve().apply {
            firstMethodOrNull { name = "getSuperBooster" }?.intercept { true }
            firstMethodOrNull { name = "isSuperBooster" }?.intercept { true }
        }
        //Source VIPStateBean
        "com.oplus.games.account.bean.VIPStateBean".toClass().resolve().apply {
            firstMethodOrNull { name = "getVipState" }?.intercept { 5 }
            firstMethodOrNull { name = "getExpireTime" }?.intercept { "2999-12-31" }
        }
        //Source UserInfo
        "com.coloros.gamespaceui.module.magicvoice.oplus.data.UserInfo".toClass().resolve().apply {
            firstMethodOrNull { name = "getExpireTime" }?.intercept { "2999-12-31" }
            firstMethodOrNull { name = "getHasTrialQualifications" }?.intercept { true }
            firstMethodOrNull { name = "getUserIdentity" }?.intercept { 3 }
        }
    }
}