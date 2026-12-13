package com.kmpstarter.generator_web.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Schema
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector
import com.kmpstarter.generator_domain.GenerateStep
import com.kmpstarter.generator_domain.ModuleGroup
import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_web.presentation.WizardStep

val ModuleGroup.icon: ImageVector
    get() = when (this) {
        ModuleGroup.FOUNDATION -> Icons.Rounded.Layers
        ModuleGroup.CORE -> Icons.Rounded.Extension
        ModuleGroup.DATABASE -> Icons.Rounded.Storage
        ModuleGroup.ANALYTICS -> Icons.Rounded.Insights
        ModuleGroup.NOTIFICATIONS -> Icons.Rounded.Notifications
        ModuleGroup.PURCHASES -> Icons.Rounded.ShoppingCart
        ModuleGroup.REMOTE_CONFIG -> Icons.Rounded.Tune
    }

/**
 * One icon per module. No `else` branch on purpose: a new [StarterModules] entry fails to compile
 * here until it gets an icon, so the web generator can't ship without it.
 */
val StarterModules.icon: ImageVector
    get() = when (this) {
        StarterModules.Starter.Core -> Icons.Rounded.Hub
        StarterModules.Starter.Utils -> Icons.Rounded.Handyman
        StarterModules.Starter.Native.Bindings -> Icons.Rounded.DeveloperBoard
        StarterModules.Starter.Ui.Utils -> Icons.Rounded.Brush
        StarterModules.Starter.Ui.Components -> Icons.Rounded.Widgets
        StarterModules.Starter.Ui.Layouts -> Icons.Rounded.Dashboard
        StarterModules.Features.Core.Data -> Icons.Rounded.DataObject
        StarterModules.Features.Core.Domain -> Icons.Rounded.Schema
        StarterModules.Features.Core.Presentation -> Icons.Rounded.Smartphone
        StarterModules.Features.Resources -> Icons.Rounded.PhotoLibrary
        StarterModules.Features.Navigation -> Icons.Rounded.Explore
        StarterModules.Features.Locale -> Icons.Rounded.Translate
        StarterModules.Features.Database -> Icons.Rounded.Storage
        StarterModules.Features.Analytics.Domain -> Icons.Rounded.QueryStats
        StarterModules.Features.Analytics.Data -> Icons.Rounded.Insights
        StarterModules.Features.Analytics.DataFirebase -> Icons.Rounded.LocalFireDepartment
        StarterModules.Features.Notifications.Core -> Icons.Rounded.Notifications
        StarterModules.Features.Notifications.Local -> Icons.Rounded.Alarm
        StarterModules.Features.Notifications.Push -> Icons.Rounded.Campaign
        StarterModules.Features.Purchases.Domain -> Icons.Rounded.Sell
        StarterModules.Features.Purchases.Data -> Icons.Rounded.Payments
        StarterModules.Features.Purchases.Presentation -> Icons.Rounded.WorkspacePremium
        StarterModules.Features.RemoteConfig.Domain -> Icons.Rounded.Tune
        StarterModules.Features.RemoteConfig.Data -> Icons.Rounded.CloudSync
        StarterModules.Features.RemoteConfig.Presentation -> Icons.Rounded.ToggleOn
    }

val WizardStep.icon: ImageVector
    get() = when (this) {
        WizardStep.PROJECT -> Icons.Rounded.Edit
        WizardStep.MODULES -> Icons.Rounded.Widgets
        WizardStep.REVIEW -> Icons.Rounded.FactCheck
    }

val GenerateStep.icon: ImageVector
    get() = when (this) {
        GenerateStep.GETTING_SOURCE_CODE -> Icons.Rounded.CloudDownload
        GenerateStep.EXTRACTING_SOURCE_CODE -> Icons.Rounded.Unarchive
        GenerateStep.REMOVING_TOOLING -> Icons.Rounded.DeleteSweep
        GenerateStep.CONFIGURING_WORKFLOWS -> Icons.Rounded.PlayCircle
        GenerateStep.CONFIGURING_MODULES -> Icons.Rounded.Widgets
        GenerateStep.CONFIGURING_GRADLE_PLUGINS -> Icons.Rounded.Build
        GenerateStep.CONFIGURING_FEATURE -> Icons.Rounded.Extension
        GenerateStep.CONFIGURING_PROJECT_NAME -> Icons.AutoMirrored.Rounded.Label
        GenerateStep.CONFIGURING_PACKAGE_NAME -> Icons.Rounded.Code
        GenerateStep.CREATING_STARTER_JSON -> Icons.Rounded.DataObject
        GenerateStep.PACKAGING_ZIP -> Icons.Rounded.FolderZip
        GenerateStep.CLEANING_UP -> Icons.Rounded.CleaningServices
        GenerateStep.SAVING_ZIP -> Icons.Rounded.FolderZip
        GenerateStep.EXTRACTING_OUTPUT -> Icons.Rounded.Unarchive
    }

/** Icons for the rows of [com.kmpstarter.generator_domain.ProjectReview.rows], by label. */
fun reviewRowIcon(label: String): ImageVector = when (label) {
    "App name" -> Icons.Rounded.Apps
    "Package" -> Icons.Rounded.Code
    "Mode" -> Icons.Rounded.AccountTree
    "Feature" -> Icons.Rounded.Extension
    "Modules" -> Icons.Rounded.Widgets
    "Workflows" -> Icons.Rounded.PlayCircle
    "Output" -> Icons.Rounded.FolderZip
    else -> Icons.Rounded.Settings
}
