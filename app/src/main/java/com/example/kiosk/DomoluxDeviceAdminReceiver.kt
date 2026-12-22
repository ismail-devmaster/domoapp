package com.example.kiosk

import android.app.admin.DeviceAdminReceiver

/**
 * Minimal DeviceAdminReceiver supporting optional Android Enterprise Device Owner
 * provisioning for fully managed wall-mounted kiosk tablets (silent Lock Task Mode).
 */
class DomoluxDeviceAdminReceiver : DeviceAdminReceiver()
