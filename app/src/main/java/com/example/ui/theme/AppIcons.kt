package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight Material-style 24dp vector icons used by Router Wi-Fi Timer, replacing the
 * ~35 MB `material-icons-extended` artifact so release AAB builds stay small and fast to publish.
 */
object AppIcons {

  val Wifi: ImageVector by lazy {
    materialIcon("Wifi") {
      // Outer arc
      moveTo(1.0f, 9.0f)
      lineTo(3.0f, 11.0f)
      curveTo(7.97f, 6.03f, 16.03f, 6.03f, 21.0f, 11.0f)
      lineTo(23.0f, 9.0f)
      curveTo(16.93f, 2.93f, 7.08f, 2.93f, 1.0f, 9.0f)
      close()
      // Inner arc
      moveTo(9.0f, 17.0f)
      lineTo(12.0f, 20.0f)
      lineTo(15.0f, 17.0f)
      curveTo(13.35f, 15.34f, 10.66f, 15.34f, 9.0f, 17.0f)
      close()
      // Middle arc
      moveTo(5.0f, 13.0f)
      lineTo(7.0f, 15.0f)
      curveTo(9.76f, 12.24f, 14.24f, 12.24f, 17.0f, 15.0f)
      lineTo(19.0f, 13.0f)
      curveTo(15.14f, 9.14f, 8.87f, 9.14f, 5.0f, 13.0f)
      close()
    }
  }

  val WifiOff: ImageVector by lazy {
    materialIcon("WifiOff") {
      moveTo(22.99f, 9.0f)
      curveTo(19.15f, 5.16f, 13.8f, 3.76f, 8.84f, 4.78f)
      lineTo(11.0f, 6.94f)
      curveTo(14.77f, 6.53f, 18.7f, 7.77f, 21.58f, 10.65f)
      lineTo(22.99f, 9.0f)
      close()
      moveTo(19.0f, 13.0f)
      curveTo(17.75f, 11.75f, 16.24f, 10.91f, 14.64f, 10.48f)
      lineTo(17.34f, 13.18f)
      lineTo(19.0f, 13.0f)
      close()
      moveTo(2.0f, 4.27f)
      lineTo(4.28f, 6.55f)
      curveTo(3.11f, 7.25f, 2.0f, 8.07f, 1.0f, 9.0f)
      lineTo(3.0f, 11.0f)
      curveTo(4.06f, 9.94f, 5.26f, 9.11f, 6.54f, 8.53f)
      lineTo(8.56f, 10.55f)
      curveTo(7.24f, 11.09f, 6.01f, 11.9f, 5.0f, 13.0f)
      lineTo(7.0f, 15.0f)
      curveTo(8.26f, 13.74f, 9.88f, 13.08f, 11.54f, 13.0f)
      lineTo(13.85f, 15.31f)
      curveTo(12.16f, 15.1f, 10.38f, 15.62f, 9.0f, 17.0f)
      lineTo(12.0f, 20.0f)
      lineTo(15.0f, 17.0f)
      curveTo(14.79f, 16.79f, 14.57f, 16.61f, 14.34f, 16.45f)
      lineTo(19.73f, 21.84f)
      lineTo(21.0f, 20.57f)
      lineTo(3.27f, 3.0f)
      lineTo(2.0f, 4.27f)
      close()
    }
  }

  val PowerSettingsNew: ImageVector by lazy {
    materialIcon("PowerSettingsNew") {
      moveTo(13.0f, 3.0f)
      horizontalLineTo(11.0f)
      verticalLineTo(13.0f)
      horizontalLineTo(13.0f)
      verticalLineTo(3.0f)
      close()
      moveTo(17.83f, 5.17f)
      lineTo(16.41f, 6.59f)
      curveTo(17.99f, 7.86f, 19.0f, 9.81f, 19.0f, 12.0f)
      curveTo(19.0f, 15.87f, 15.87f, 19.0f, 12.0f, 19.0f)
      curveTo(8.13f, 19.0f, 5.0f, 15.87f, 5.0f, 12.0f)
      curveTo(5.0f, 9.81f, 6.01f, 7.86f, 7.58f, 6.58f)
      lineTo(6.17f, 5.17f)
      curveTo(4.23f, 6.82f, 3.0f, 9.26f, 3.0f, 12.0f)
      curveTo(3.0f, 16.97f, 7.03f, 21.0f, 12.0f, 21.0f)
      curveTo(16.97f, 21.0f, 21.0f, 16.97f, 21.0f, 12.0f)
      curveTo(21.0f, 9.26f, 19.77f, 6.82f, 17.83f, 5.17f)
      close()
    }
  }

  val ErrorOutline: ImageVector by lazy {
    materialIcon("ErrorOutline") {
      moveTo(11.0f, 15.0f)
      horizontalLineTo(13.0f)
      verticalLineTo(17.0f)
      horizontalLineTo(11.0f)
      verticalLineTo(15.0f)
      close()
      moveTo(11.0f, 7.0f)
      horizontalLineTo(13.0f)
      verticalLineTo(13.0f)
      horizontalLineTo(11.0f)
      verticalLineTo(7.0f)
      close()
      moveTo(11.99f, 2.0f)
      curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
      curveTo(2.0f, 17.52f, 6.47f, 22.0f, 11.99f, 22.0f)
      curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
      curveTo(22.0f, 6.48f, 17.52f, 2.0f, 11.99f, 2.0f)
      close()
      moveTo(12.0f, 20.0f)
      curveTo(7.58f, 20.0f, 4.0f, 16.42f, 4.0f, 12.0f)
      curveTo(4.0f, 7.58f, 7.58f, 4.0f, 12.0f, 4.0f)
      curveTo(16.42f, 4.0f, 20.0f, 7.58f, 20.0f, 12.0f)
      curveTo(20.0f, 16.42f, 16.42f, 20.0f, 12.0f, 20.0f)
      close()
    }
  }

  val History: ImageVector by lazy {
    materialIcon("History") {
      moveTo(13.0f, 3.0f)
      curveTo(8.03f, 3.0f, 4.0f, 7.03f, 4.0f, 12.0f)
      horizontalLineTo(1.0f)
      lineTo(4.89f, 15.89f)
      lineTo(4.96f, 16.03f)
      lineTo(9.0f, 12.0f)
      horizontalLineTo(6.0f)
      curveTo(6.0f, 8.13f, 9.13f, 5.0f, 13.0f, 5.0f)
      curveTo(16.87f, 5.0f, 20.0f, 8.13f, 20.0f, 12.0f)
      curveTo(20.0f, 15.87f, 16.87f, 19.0f, 13.0f, 19.0f)
      curveTo(11.07f, 19.0f, 9.32f, 18.21f, 8.06f, 16.94f)
      lineTo(6.64f, 18.36f)
      curveTo(8.27f, 19.99f, 10.51f, 21.0f, 13.0f, 21.0f)
      curveTo(17.97f, 21.0f, 22.0f, 16.97f, 22.0f, 12.0f)
      curveTo(22.0f, 7.03f, 17.97f, 3.0f, 13.0f, 3.0f)
      close()
      moveTo(12.0f, 8.0f)
      verticalLineTo(13.0f)
      lineTo(16.28f, 15.54f)
      lineTo(17.0f, 14.33f)
      lineTo(13.5f, 12.25f)
      verticalLineTo(8.0f)
      horizontalLineTo(12.0f)
      close()
    }
  }

  val Schedule: ImageVector by lazy {
    materialIcon("Schedule") {
      moveTo(11.99f, 2.0f)
      curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
      curveTo(2.0f, 17.52f, 6.47f, 22.0f, 11.99f, 22.0f)
      curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
      curveTo(22.0f, 6.48f, 17.52f, 2.0f, 11.99f, 2.0f)
      close()
      moveTo(12.0f, 20.0f)
      curveTo(7.58f, 20.0f, 4.0f, 16.42f, 4.0f, 12.0f)
      curveTo(4.0f, 7.58f, 7.58f, 4.0f, 12.0f, 4.0f)
      curveTo(16.42f, 4.0f, 20.0f, 7.58f, 20.0f, 12.0f)
      curveTo(20.0f, 16.42f, 16.42f, 20.0f, 12.0f, 20.0f)
      close()
      moveTo(12.5f, 7.0f)
      horizontalLineTo(11.0f)
      verticalLineTo(13.0f)
      lineTo(16.25f, 16.15f)
      lineTo(17.0f, 14.92f)
      lineTo(12.5f, 12.25f)
      verticalLineTo(7.0f)
      close()
    }
  }

  val Alarm: ImageVector by lazy {
    materialIcon("Alarm") {
      moveTo(22.0f, 5.72f)
      lineTo(17.4f, 1.86f)
      lineTo(16.11f, 3.39f)
      lineTo(20.71f, 7.25f)
      lineTo(22.0f, 5.72f)
      close()
      moveTo(7.88f, 3.39f)
      lineTo(6.6f, 1.86f)
      lineTo(2.0f, 5.71f)
      lineTo(3.29f, 7.24f)
      lineTo(7.88f, 3.39f)
      close()
      moveTo(12.5f, 8.0f)
      horizontalLineTo(11.0f)
      verticalLineTo(14.0f)
      lineTo(15.75f, 16.85f)
      lineTo(16.5f, 15.62f)
      lineTo(12.5f, 13.25f)
      verticalLineTo(8.0f)
      close()
      moveTo(12.0f, 4.0f)
      curveTo(7.03f, 4.0f, 3.0f, 8.03f, 3.0f, 13.0f)
      curveTo(3.0f, 17.97f, 7.02f, 22.0f, 12.0f, 22.0f)
      curveTo(16.97f, 22.0f, 21.0f, 17.97f, 21.0f, 13.0f)
      curveTo(21.0f, 8.03f, 16.97f, 4.0f, 12.0f, 4.0f)
      close()
      moveTo(12.0f, 20.0f)
      curveTo(8.13f, 20.0f, 5.0f, 16.87f, 5.0f, 13.0f)
      curveTo(5.0f, 9.13f, 8.13f, 6.0f, 12.0f, 6.0f)
      curveTo(15.87f, 6.0f, 19.0f, 9.13f, 19.0f, 13.0f)
      curveTo(19.0f, 16.87f, 15.87f, 20.0f, 12.0f, 20.0f)
      close()
    }
  }

  val AlarmOn: ImageVector by lazy {
    materialIcon("AlarmOn") {
      moveTo(22.0f, 5.72f)
      lineTo(17.4f, 1.86f)
      lineTo(16.11f, 3.39f)
      lineTo(20.71f, 7.25f)
      lineTo(22.0f, 5.72f)
      close()
      moveTo(7.88f, 3.39f)
      lineTo(6.6f, 1.86f)
      lineTo(2.0f, 5.71f)
      lineTo(3.29f, 7.24f)
      lineTo(7.88f, 3.39f)
      close()
      moveTo(12.0f, 4.0f)
      curveTo(7.03f, 4.0f, 3.0f, 8.03f, 3.0f, 13.0f)
      curveTo(3.0f, 17.97f, 7.02f, 22.0f, 12.0f, 22.0f)
      curveTo(16.97f, 22.0f, 21.0f, 17.97f, 21.0f, 13.0f)
      curveTo(21.0f, 8.03f, 16.97f, 4.0f, 12.0f, 4.0f)
      close()
      moveTo(12.0f, 20.0f)
      curveTo(8.13f, 20.0f, 5.0f, 16.87f, 5.0f, 13.0f)
      curveTo(5.0f, 9.13f, 8.13f, 6.0f, 12.0f, 6.0f)
      curveTo(15.87f, 6.0f, 19.0f, 9.13f, 19.0f, 13.0f)
      curveTo(19.0f, 16.87f, 15.87f, 20.0f, 12.0f, 20.0f)
      close()
      moveTo(10.54f, 14.53f)
      lineTo(8.41f, 12.4f)
      lineTo(7.35f, 13.46f)
      lineTo(10.53f, 16.64f)
      lineTo(16.53f, 10.64f)
      lineTo(15.47f, 9.58f)
      lineTo(10.54f, 14.53f)
      close()
    }
  }

  val NotificationsActive: ImageVector by lazy {
    materialIcon("NotificationsActive") {
      moveTo(12.0f, 22.0f)
      curveTo(13.1f, 22.0f, 14.0f, 21.1f, 14.0f, 20.0f)
      horizontalLineTo(10.0f)
      curveTo(10.0f, 21.1f, 10.9f, 22.0f, 12.0f, 22.0f)
      close()
      moveTo(18.0f, 16.0f)
      verticalLineTo(11.0f)
      curveTo(18.0f, 7.93f, 16.36f, 5.36f, 13.5f, 4.68f)
      verticalLineTo(4.0f)
      curveTo(13.5f, 3.17f, 12.83f, 2.5f, 12.0f, 2.5f)
      curveTo(11.17f, 2.5f, 10.5f, 3.17f, 10.5f, 4.0f)
      verticalLineTo(4.68f)
      curveTo(7.63f, 5.36f, 6.0f, 7.92f, 6.0f, 11.0f)
      verticalLineTo(16.0f)
      lineTo(4.0f, 18.0f)
      verticalLineTo(19.0f)
      horizontalLineTo(20.0f)
      verticalLineTo(18.0f)
      lineTo(18.0f, 16.0f)
      close()
      moveTo(16.0f, 17.0f)
      horizontalLineTo(8.0f)
      verticalLineTo(11.0f)
      curveTo(8.0f, 8.52f, 9.51f, 6.5f, 12.0f, 6.5f)
      curveTo(14.49f, 6.5f, 16.0f, 8.52f, 16.0f, 11.0f)
      verticalLineTo(17.0f)
      close()
    }
  }

  val Router: ImageVector by lazy {
    materialIcon("Router") {
      moveTo(20.2f, 5.9f)
      lineTo(21.0f, 5.1f)
      curveTo(19.6f, 3.7f, 17.8f, 3.0f, 16.0f, 3.0f)
      curveTo(14.2f, 3.0f, 12.4f, 3.7f, 11.0f, 5.1f)
      lineTo(11.8f, 5.9f)
      curveTo(14.1f, 3.6f, 17.9f, 3.6f, 20.2f, 5.9f)
      close()
      moveTo(19.3f, 6.7f)
      curveTo(17.5f, 4.9f, 14.5f, 4.9f, 12.7f, 6.7f)
      lineTo(13.5f, 7.5f)
      curveTo(14.9f, 6.1f, 17.1f, 6.1f, 18.5f, 7.5f)
      lineTo(19.3f, 6.7f)
      close()
      moveTo(19.0f, 13.0f)
      horizontalLineTo(17.0f)
      verticalLineTo(9.0f)
      horizontalLineTo(15.0f)
      verticalLineTo(13.0f)
      horizontalLineTo(5.0f)
      curveTo(3.9f, 13.0f, 3.0f, 13.9f, 3.0f, 15.0f)
      verticalLineTo(19.0f)
      curveTo(3.0f, 20.1f, 3.9f, 21.0f, 5.0f, 21.0f)
      horizontalLineTo(19.0f)
      curveTo(20.1f, 21.0f, 21.0f, 20.1f, 21.0f, 19.0f)
      verticalLineTo(15.0f)
      curveTo(21.0f, 13.9f, 20.1f, 13.0f, 19.0f, 13.0f)
      close()
      moveTo(8.0f, 18.0f)
      horizontalLineTo(6.0f)
      verticalLineTo(16.0f)
      horizontalLineTo(8.0f)
      verticalLineTo(18.0f)
      close()
      moveTo(11.5f, 18.0f)
      horizontalLineTo(9.5f)
      verticalLineTo(16.0f)
      horizontalLineTo(11.5f)
      verticalLineTo(18.0f)
      close()
      moveTo(15.0f, 18.0f)
      horizontalLineTo(13.0f)
      verticalLineTo(16.0f)
      horizontalLineTo(15.0f)
      verticalLineTo(18.0f)
      close()
    }
  }

  val Shield: ImageVector by lazy {
    materialIcon("Shield") {
      moveTo(12.0f, 1.0f)
      lineTo(3.0f, 5.0f)
      verticalLineTo(11.0f)
      curveTo(3.0f, 16.55f, 6.84f, 21.74f, 12.0f, 23.0f)
      curveTo(17.16f, 21.74f, 21.0f, 16.55f, 21.0f, 11.0f)
      verticalLineTo(5.0f)
      lineTo(12.0f, 1.0f)
      close()
    }
  }

  val VerifiedUser: ImageVector by lazy {
    materialIcon("VerifiedUser") {
      moveTo(12.0f, 1.0f)
      lineTo(3.0f, 5.0f)
      verticalLineTo(11.0f)
      curveTo(3.0f, 16.55f, 6.84f, 21.74f, 12.0f, 23.0f)
      curveTo(17.16f, 21.74f, 21.0f, 16.55f, 21.0f, 11.0f)
      verticalLineTo(5.0f)
      lineTo(12.0f, 1.0f)
      close()
      moveTo(10.0f, 17.0f)
      lineTo(6.0f, 13.0f)
      lineTo(7.41f, 11.59f)
      lineTo(10.0f, 14.17f)
      lineTo(16.59f, 7.58f)
      lineTo(18.0f, 9.0f)
      lineTo(10.0f, 17.0f)
      close()
    }
  }

  val Key: ImageVector by lazy {
    materialIcon("Key") {
      moveTo(12.65f, 10.0f)
      curveTo(11.83f, 7.67f, 9.61f, 6.0f, 7.0f, 6.0f)
      curveTo(3.69f, 6.0f, 1.0f, 8.69f, 1.0f, 12.0f)
      curveTo(1.0f, 15.31f, 3.69f, 18.0f, 7.0f, 18.0f)
      curveTo(9.61f, 18.0f, 11.83f, 16.33f, 12.65f, 14.0f)
      horizontalLineTo(17.0f)
      verticalLineTo(18.0f)
      horizontalLineTo(21.0f)
      verticalLineTo(14.0f)
      horizontalLineTo(23.0f)
      verticalLineTo(10.0f)
      horizontalLineTo(12.65f)
      close()
      moveTo(7.0f, 14.0f)
      curveTo(5.9f, 14.0f, 5.0f, 13.1f, 5.0f, 12.0f)
      curveTo(5.0f, 10.9f, 5.9f, 10.0f, 7.0f, 10.0f)
      curveTo(8.1f, 10.0f, 9.0f, 10.9f, 9.0f, 12.0f)
      curveTo(9.0f, 13.1f, 8.1f, 14.0f, 7.0f, 14.0f)
      close()
    }
  }

  val Visibility: ImageVector by lazy {
    materialIcon("Visibility") {
      moveTo(12.0f, 6.0f)
      curveTo(15.79f, 6.0f, 19.17f, 8.13f, 20.82f, 11.5f)
      curveTo(19.17f, 14.87f, 15.79f, 17.0f, 12.0f, 17.0f)
      curveTo(8.21f, 17.0f, 4.83f, 14.87f, 3.18f, 11.5f)
      curveTo(4.83f, 8.13f, 8.21f, 6.0f, 12.0f, 6.0f)
      moveTo(12.0f, 4.0f)
      curveTo(7.0f, 4.0f, 2.73f, 7.11f, 1.0f, 11.5f)
      curveTo(2.73f, 15.89f, 7.0f, 19.0f, 12.0f, 19.0f)
      curveTo(17.0f, 19.0f, 21.27f, 15.89f, 23.0f, 11.5f)
      curveTo(21.27f, 7.11f, 17.0f, 4.0f, 12.0f, 4.0f)
      close()
      moveTo(12.0f, 9.0f)
      curveTo(13.38f, 9.0f, 14.5f, 10.12f, 14.5f, 11.5f)
      curveTo(14.5f, 12.88f, 13.38f, 14.0f, 12.0f, 14.0f)
      curveTo(10.62f, 14.0f, 9.5f, 12.88f, 9.5f, 11.5f)
      curveTo(9.5f, 10.12f, 10.62f, 9.0f, 12.0f, 9.0f)
      close()
    }
  }

  val VisibilityOff: ImageVector by lazy {
    materialIcon("VisibilityOff") {
      moveTo(12.0f, 6.0f)
      curveTo(15.79f, 6.0f, 19.17f, 8.13f, 20.82f, 11.5f)
      curveTo(20.23f, 12.72f, 19.4f, 13.77f, 18.41f, 14.62f)
      lineTo(19.83f, 16.04f)
      curveTo(21.21f, 14.81f, 22.31f, 13.26f, 23.0f, 11.5f)
      curveTo(21.27f, 7.11f, 17.0f, 4.0f, 12.0f, 4.0f)
      curveTo(10.6f, 4.0f, 9.26f, 4.25f, 8.02f, 4.7f)
      lineTo(9.67f, 6.35f)
      curveTo(10.42f, 6.12f, 11.2f, 6.0f, 12.0f, 6.0f)
      close()
      moveTo(2.01f, 3.87f)
      lineTo(4.69f, 6.55f)
      curveTo(3.06f, 7.83f, 1.77f, 9.53f, 1.0f, 11.5f)
      curveTo(2.73f, 15.89f, 7.0f, 19.0f, 12.0f, 19.0f)
      curveTo(13.52f, 19.0f, 14.98f, 18.71f, 16.32f, 18.18f)
      lineTo(19.74f, 21.6f)
      lineTo(21.15f, 20.19f)
      lineTo(3.42f, 2.45f)
      lineTo(2.01f, 3.87f)
      close()
      moveTo(12.0f, 17.0f)
      curveTo(8.21f, 17.0f, 4.83f, 14.87f, 3.18f, 11.5f)
      curveTo(3.87f, 10.08f, 4.87f, 8.88f, 6.12f, 7.98f)
      lineTo(8.17f, 10.03f)
      curveTo(8.06f, 10.5f, 8.0f, 11.0f, 8.0f, 11.5f)
      curveTo(8.0f, 13.71f, 9.79f, 15.5f, 12.0f, 15.5f)
      curveTo(12.5f, 15.5f, 13.0f, 15.44f, 13.47f, 15.33f)
      lineTo(14.77f, 16.63f)
      curveTo(13.88f, 16.87f, 12.95f, 17.0f, 12.0f, 17.0f)
      close()
    }
  }

  val Cancel: ImageVector by lazy {
    materialIcon("Cancel") {
      moveTo(12.0f, 2.0f)
      curveTo(6.47f, 2.0f, 2.0f, 6.47f, 2.0f, 12.0f)
      curveTo(2.0f, 17.53f, 6.47f, 22.0f, 12.0f, 22.0f)
      curveTo(17.53f, 22.0f, 22.0f, 17.53f, 22.0f, 12.0f)
      curveTo(22.0f, 6.47f, 17.53f, 2.0f, 12.0f, 2.0f)
      close()
      moveTo(17.0f, 15.59f)
      lineTo(15.59f, 17.0f)
      lineTo(12.0f, 13.41f)
      lineTo(8.41f, 17.0f)
      lineTo(7.0f, 15.59f)
      lineTo(10.59f, 12.0f)
      lineTo(7.0f, 8.41f)
      lineTo(8.41f, 7.0f)
      lineTo(12.0f, 10.59f)
      lineTo(15.59f, 7.0f)
      lineTo(17.0f, 8.41f)
      lineTo(13.41f, 12.0f)
      lineTo(17.0f, 15.59f)
      close()
    }
  }

  val Bedtime: ImageVector by lazy {
    materialIcon("Bedtime") {
      moveTo(12.34f, 2.02f)
      curveTo(6.59f, 1.82f, 2.0f, 6.42f, 2.0f, 12.0f)
      curveTo(2.0f, 17.52f, 6.48f, 22.0f, 12.0f, 22.0f)
      curveTo(15.71f, 22.0f, 18.94f, 19.98f, 20.66f, 16.97f)
      curveTo(16.05f, 16.82f, 12.34f, 13.04f, 12.34f, 8.38f)
      curveTo(12.34f, 6.08f, 13.24f, 3.99f, 14.7f, 2.45f)
      curveTo(13.94f, 2.18f, 13.15f, 2.05f, 12.34f, 2.02f)
      close()
    }
  }

  val HourglassTop: ImageVector by lazy {
    materialIcon("HourglassTop") {
      moveTo(6.0f, 2.0f)
      lineTo(6.01f, 8.0f)
      lineTo(10.0f, 12.0f)
      lineTo(6.01f, 16.01f)
      lineTo(6.0f, 22.0f)
      horizontalLineTo(18.0f)
      verticalLineTo(16.0f)
      lineTo(14.0f, 12.0f)
      lineTo(18.0f, 8.01f)
      verticalLineTo(2.0f)
      horizontalLineTo(6.0f)
      close()
      moveTo(16.0f, 16.5f)
      verticalLineTo(20.0f)
      horizontalLineTo(8.0f)
      verticalLineTo(16.5f)
      lineTo(12.0f, 12.5f)
      lineTo(16.0f, 16.5f)
      close()
    }
  }

  val Keyboard: ImageVector by lazy {
    materialIcon("Keyboard") {
      moveTo(20.0f, 5.0f)
      horizontalLineTo(4.0f)
      curveTo(2.9f, 5.0f, 2.01f, 5.9f, 2.01f, 7.0f)
      lineTo(2.0f, 17.0f)
      curveTo(2.0f, 18.1f, 2.9f, 19.0f, 4.0f, 19.0f)
      horizontalLineTo(20.0f)
      curveTo(21.1f, 19.0f, 22.0f, 18.1f, 22.0f, 17.0f)
      verticalLineTo(7.0f)
      curveTo(22.0f, 5.9f, 21.1f, 5.0f, 20.0f, 5.0f)
      close()
      moveTo(11.0f, 8.0f)
      horizontalLineTo(13.0f)
      verticalLineTo(10.0f)
      horizontalLineTo(11.0f)
      verticalLineTo(8.0f)
      close()
      moveTo(11.0f, 11.0f)
      horizontalLineTo(13.0f)
      verticalLineTo(13.0f)
      horizontalLineTo(11.0f)
      verticalLineTo(11.0f)
      close()
      moveTo(8.0f, 8.0f)
      horizontalLineTo(10.0f)
      verticalLineTo(10.0f)
      horizontalLineTo(8.0f)
      verticalLineTo(8.0f)
      close()
      moveTo(8.0f, 11.0f)
      horizontalLineTo(10.0f)
      verticalLineTo(13.0f)
      horizontalLineTo(8.0f)
      verticalLineTo(11.0f)
      close()
      moveTo(7.0f, 13.0f)
      horizontalLineTo(5.0f)
      verticalLineTo(11.0f)
      horizontalLineTo(7.0f)
      verticalLineTo(13.0f)
      close()
      moveTo(7.0f, 10.0f)
      horizontalLineTo(5.0f)
      verticalLineTo(8.0f)
      horizontalLineTo(7.0f)
      verticalLineTo(10.0f)
      close()
      moveTo(16.0f, 17.0f)
      horizontalLineTo(8.0f)
      verticalLineTo(15.0f)
      horizontalLineTo(16.0f)
      verticalLineTo(17.0f)
      close()
      moveTo(16.0f, 13.0f)
      horizontalLineTo(14.0f)
      verticalLineTo(11.0f)
      horizontalLineTo(16.0f)
      verticalLineTo(13.0f)
      close()
      moveTo(16.0f, 10.0f)
      horizontalLineTo(14.0f)
      verticalLineTo(8.0f)
      horizontalLineTo(16.0f)
      verticalLineTo(10.0f)
      close()
      moveTo(19.0f, 13.0f)
      horizontalLineTo(17.0f)
      verticalLineTo(11.0f)
      horizontalLineTo(19.0f)
      verticalLineTo(13.0f)
      close()
      moveTo(19.0f, 10.0f)
      horizontalLineTo(17.0f)
      verticalLineTo(8.0f)
      horizontalLineTo(19.0f)
      verticalLineTo(10.0f)
      close()
    }
  }

  private fun materialIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
      )
      .path(fill = SolidColor(Color.Black), pathBuilder = block)
      .build()
}
