package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.ExerciseType

/** 内置运动项目与目录 MET 的唯一来源，供种子数据和本地建议共用。 */
object ExerciseCatalog {
    const val VERSION = "demo-met-3"
    const val MANUAL_SOURCE_VERSION = "manual-entry-v1"
    const val OTHER_ID = "other"
    const val BRISK_WALK_ID = "brisk_walk"
    const val CYCLE_ID = "cycle"
    const val STRETCH_ID = "stretch"

    val types: List<ExerciseType> = listOf(
        ExerciseType("walk", "步行", 3.5, category = "有氧"),
        ExerciseType("brisk_walk", "快走", 4.3, category = "有氧"),
        ExerciseType("jog", "慢跑", 7.0, category = "有氧"),
        ExerciseType("run", "跑步", 9.8, category = "有氧"),
        ExerciseType("cycle", "骑行", 6.8, category = "有氧"),
        ExerciseType("rope", "跳绳", 11.0, category = "有氧"),
        ExerciseType("swim", "游泳", 6.0, category = "有氧"),
        ExerciseType("stairs", "爬楼梯", 8.8, category = "有氧"),
        ExerciseType("strength", "力量训练", 5.0, isStrength = true, category = "力量"),
        ExerciseType("hiit", "高强度间歇", 8.0, category = "力量"),
        ExerciseType("badminton", "羽毛球", 5.5, category = "球类"),
        ExerciseType("yoga", "瑜伽", 2.5, category = "舒缓"),
        ExerciseType("stretch", "拉伸", 2.3, category = "舒缓"),
        ExerciseType("other", "其他", 0.0, category = "其他"),
    )

    fun type(id: String): ExerciseType = types.first { it.id == id }
}
