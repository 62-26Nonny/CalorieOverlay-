package com.calorieoverlay

import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class NutritionResult(
    val foodName: String,
    val calories: Int,
    val protein: Float,
    val carbs: Float,
    val fat: Float,
    val sugar: Float,
    val isFound: Boolean,
    val errorMessage: String = ""
)

class ClaudeApiClient(private val apiKey: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    fun analyzeFood(text: String, callback: (NutritionResult) -> Unit) {
        val systemPrompt = """You are a nutrition expert. When given text that may contain food items, 
analyze it and provide calorie and macro nutrition estimates.

CRITICAL: You MUST respond with ONLY valid JSON, no other text, no markdown backticks.

If food is found, respond with:
{
  "found": true,
  "food_name": "ชื่ออาหาร",
  "calories": 350,
  "protein_g": 15.5,
  "carbs_g": 45.0,
  "fat_g": 12.0,
  "sugar_g": 8.0
}

If no food is identifiable, respond with:
{
  "found": false,
  "reason": "ข้อความไม่ระบุอาหาร"
}

Base estimates on typical serving sizes for Thai food. Use reasonable estimates if exact data is unavailable."""

        val userMessage = "วิเคราะห์ข้อความนี้และคำนวณแคลลอรี: \"$text\""

        val requestBody = JSONObject().apply {
            put("model", "claude-sonnet-4-6")
            put("max_tokens", 256)
            put("system", systemPrompt)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userMessage)
                })
            })
        }

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                callback(
                    NutritionResult(
                        foodName = text,
                        calories = 0,
                        protein = 0f,
                        carbs = 0f,
                        fat = 0f,
                        sugar = 0f,
                        isFound = false,
                        errorMessage = "เชื่อมต่อ API ไม่ได้: ${e.message}"
                    )
                )
            }

            override fun onResponse(call: Call, response: Response) {
                val bodyStr = response.body?.string() ?: ""
                try {
                    if (!response.isSuccessful) {
                        callback(
                            NutritionResult(
                                foodName = text,
                                calories = 0,
                                protein = 0f,
                                carbs = 0f,
                                fat = 0f,
                                sugar = 0f,
                                isFound = false,
                                errorMessage = "API Error ${response.code}"
                            )
                        )
                        return
                    }

                    val responseJson = JSONObject(bodyStr)
                    val contentText = responseJson
                        .getJSONArray("content")
                        .getJSONObject(0)
                        .getString("text")
                        .trim()

                    // Clean JSON (remove backticks if any)
                    val cleanJson = contentText
                        .removePrefix("```json")
                        .removePrefix("```")
                        .removeSuffix("```")
                        .trim()

                    val result = JSONObject(cleanJson)
                    val found = result.optBoolean("found", false)

                    if (found) {
                        callback(
                            NutritionResult(
                                foodName = result.optString("food_name", text),
                                calories = result.optInt("calories", 0),
                                protein = result.optDouble("protein_g", 0.0).toFloat(),
                                carbs = result.optDouble("carbs_g", 0.0).toFloat(),
                                fat = result.optDouble("fat_g", 0.0).toFloat(),
                                sugar = result.optDouble("sugar_g", 0.0).toFloat(),
                                isFound = true
                            )
                        )
                    } else {
                        callback(
                            NutritionResult(
                                foodName = text,
                                calories = 0,
                                protein = 0f,
                                carbs = 0f,
                                fat = 0f,
                                sugar = 0f,
                                isFound = false,
                                errorMessage = result.optString("reason", "ข้อความไม่สามารถระบุอาหารได้")
                            )
                        )
                    }
                } catch (e: Exception) {
                    callback(
                        NutritionResult(
                            foodName = text,
                            calories = 0,
                            protein = 0f,
                            carbs = 0f,
                            fat = 0f,
                            sugar = 0f,
                            isFound = false,
                            errorMessage = "ไม่สามารถคำนวณแคลได้"
                        )
                    )
                }
            }
        })
    }
}
