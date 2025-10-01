package com.example.automatedgooglemapsservice

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

class YourAutomationService : AccessibilityService() {

    private var previousNode: AccessibilityNodeInfo? = null
    private var stringFound: String? = null //hacky approach, need to focus on work rn. Will revisit if have time

    override fun onServiceConnected() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (
            event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.packageName == "com.google.android.apps.maps"
        ) {
            runBlocking {
                handleGoogleMapsOpened(rootInActiveWindow)
            }
        }
    }

    override fun onInterrupt() {}

    private fun enterText(node: AccessibilityNodeInfo, text: String): Boolean {
        val arguments = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        Log.d("Ohoy", arguments.toString())
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    // Function to automate the sequence
    private suspend fun handleGoogleMapsOpened(rootNode: AccessibilityNodeInfo?) {
        if (rootNode == null) {
            return
        }

        // region Step 2: Tap search bar
        val searchBarNodes = rootNode.findAccessibilityNodeInfosByText("Search here")

        val searchBar = searchBarNodes.firstOrNull {
            it.className == "android.widget.EditText" && it.isClickable
        }
        delay(1000)
        // endregion

        if (searchBar != null && searchBar.isClickable) {
            //region Step 3: input KL Eco City
            clickNode(searchBar)
            delay(1000)

            val focusedNode = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)

            if (focusedNode != null && focusedNode.className == "android.widget.EditText") {
                enterText(focusedNode, "KL Eco city")
            } else {
                Log.e("Ohoy", "Failed to find the focused EditText after clicking the search bar.")
                return
            }

            delay(1000)
            //endregion

            // region Step 4: Tap on first option in search list
            val rootNode = rootInActiveWindow ?: return
            val firstResultNode = findClickableParentByDescendantText(rootNode, "KL Eco City - Menara 2")

            Log.d("Ohoy", "Target Node Class: ${firstResultNode?.className}, Clickable: ${firstResultNode?.isClickable}")

            firstResultNode?.let {
                clickNode(it)
            }
            // endregion
        }

        // Step 5
        searchAndInteract(rootInActiveWindow, 0, 5)
        delay(1000)

        // Step 6.1
        searchAndInteract(rootInActiveWindow, 0, 6)

        //Step 6.2
        searchAndInteract(rootInActiveWindow, 0, 7)
    }

    private fun searchAndInteract(
        nodeInfo: AccessibilityNodeInfo?,
        depth: Int = 0,
        step: Int
    ) {
        if (nodeInfo == null) return

        val padding = " ".repeat(depth * 2)
        val viewId = nodeInfo.viewIdResourceName ?: "N/A"
        val className = nodeInfo.className
        val text = nodeInfo.text ?: "N/A"
        val contentDesc = nodeInfo.contentDescription ?: "N/A"

        val displayString = "$padding Class: $className, ID: $viewId, Text: $text, ContentDesc: $contentDesc, Clickable: ${nodeInfo.isClickable}"
        Log.d("MapsInspector", displayString)

        when(step) {
            5 -> {
                if(
                    className == "android.widget.ImageView" &&
                    contentDesc == "Photo" &&
                    nodeInfo.isClickable
                ) {
                    clickNode(nodeInfo)
                    return
                }
            }
            6 -> {
                if(
                    previousNode != null &&
                    nodeInfo.className == "android.widget.CompoundButton" &&
                    nodeInfo.contentDescription == "React" &&
                    nodeInfo.isClickable &&
                    stringFound == null
                ) {

                    stringFound = previousNode!!.text.toString()
                    Log.d("Ohoy", "Found the string: " + stringFound)
                    return
                }

                previousNode = nodeInfo
            }
            7 -> {
                if(
                    className == "android.widget.Button" &&
                    contentDesc == "Close" &&
                    nodeInfo.isClickable
                ) {
                    clickNode(nodeInfo)
                    return
                }
            }
        }

        for (i in 0 until nodeInfo.childCount) {
            searchAndInteract(nodeInfo.getChild(i), depth + 1, step)
        }
    }

    private fun findClickableParentByDescendantText(rootNode: AccessibilityNodeInfo, text: String): AccessibilityNodeInfo? {
        val textNodes = rootNode.findAccessibilityNodeInfosByText(text)

        val targetTextNode = textNodes.firstOrNull {
            it.className == "android.widget.TextView" && it.text?.contains(text) == true
        }

        if (targetTextNode != null) {
            var clickableParent: AccessibilityNodeInfo? = targetTextNode.parent
            var loopCount = 0
            while (clickableParent != null && !clickableParent.isClickable && loopCount < 10) {
                clickableParent = clickableParent.parent
                loopCount++
            }
            if (clickableParent != null && clickableParent.isClickable) {
                return clickableParent
            }
        }

        return null
    }
}

fun onAutomationButtonClick(context: Context) {
    if (isAccessibilityServiceEnabled(context, YourAutomationService::class.java)) {
        val mapIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
        mapIntent.setPackage("com.google.android.apps.maps")
        if (mapIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(mapIntent)
        }
        else {
            Log.d("Ohoy", mapIntent.toString())
        }
    }
    else {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        context.startActivity(intent)
        Toast.makeText(context, "Please enable YourAutomationService", Toast.LENGTH_LONG).show()
    }
}

// Helper function to check if the service is enabled
fun isAccessibilityServiceEnabled(context: Context, service: Class<*>): Boolean {
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    )
    val componentName = ComponentName(context, service)
    return enabledServices?.contains(componentName.flattenToString()) == true
}