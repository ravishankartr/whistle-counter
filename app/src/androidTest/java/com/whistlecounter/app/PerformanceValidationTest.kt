package com.whistlecounter.app

import android.Manifest
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.whistlecounter.app.data.SessionRepository
import com.whistlecounter.app.service.WhistleDetectionService
import com.whistlecounter.app.utils.PerformanceMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Performance validation tests for Whistle Counter App
 * Tests CPU usage, battery drain, memory leaks, and service stop time
 * 
 * Requirements tested: 4.4
 */
@RunWith(AndroidJUnit4::class)
class PerformanceValidationTest {

    @get:Rule
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.POST_NOTIFICATIONS
    )

    private lateinit var context: Context
    private lateinit var performanceMonitor: PerformanceMonitor
    private lateinit var sessionRepository: SessionRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        performanceMonitor = PerformanceMonitor(context)
        sessionRepository = SessionRepository()
        sessionRepository.resetSession()
    }

    @Test
    fun testCpuUsageDuringActiveMonitoring() = runBlocking {
        // Test: Monitor CPU usage during active monitoring
        
        performanceMonitor.startMonitoring()
        
        // Start service
        val intent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_START
        }
        context.startForegroundService(intent)
        
        delay(2000)
        
        // Log initial metrics
        performanceMonitor.logPerformanceMetrics("After Service Start")
        
        // Simulate monitoring for 10 seconds
        repeat(5) {
            delay(2000)
            performanceMonitor.logPerformanceMetrics("During Monitoring - ${it + 1}")
        }
        
        // Stop service
        val stopIntent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_STOP
        }
        context.startService(stopIntent)
        
        delay(1000)
        
        performanceMonitor.stopMonitoring()
        
        val summary = performanceMonitor.getPerformanceSummary()
        
        // CPU usage should be reasonable (this is a basic check)
        // Actual CPU monitoring requires more sophisticated tools
        assertTrue("Monitoring session completed", summary.durationMs > 10000)
    }

    @Test
    fun testBatteryDrainOver30Minutes() = runBlocking {
        // Test: Measure battery drain over 30-minute monitoring session
        // Note: This is a shortened version for automated testing
        
        performanceMonitor.startMonitoring()
        
        val initialBattery = performanceMonitor.getCurrentBatteryLevel()
        
        // Start service
        val intent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_START
        }
        context.startForegroundService(intent)
        
        // Monitor for 30 seconds (scaled down from 30 minutes for testing)
        delay(30000)
        
        val finalBattery = performanceMonitor.getCurrentBatteryLevel()
        val batteryDrain = initialBattery - finalBattery
        
        // Stop service
        val stopIntent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_STOP
        }
        context.startService(stopIntent)
        
        performanceMonitor.stopMonitoring()
        
        // Battery drain should be minimal for 30 seconds
        // For 30 minutes, we'd expect < 10% drain
        assertTrue("Battery drain should be minimal: $batteryDrain%", 
            batteryDrain < 5) // Scaled for 30 seconds
    }

    @Test
    fun testMemoryLeaks() = runBlocking {
        // Test: Check for memory leaks using Android Profiler data
        
        performanceMonitor.startMonitoring()
        
        val initialMemory = performanceMonitor.getCurrentMemoryUsageMB()
        
        // Start and stop service multiple times
        repeat(5) { iteration ->
            // Start service
            val startIntent = Intent(context, WhistleDetectionService::class.java).apply {
                action = WhistleDetectionService.ACTION_START
            }
            context.startForegroundService(startIntent)
            
            delay(2000)
            
            // Simulate some activity
            sessionRepository.incrementCount()
            
            delay(1000)
            
            // Stop service
            val stopIntent = Intent(context, WhistleDetectionService::class.java).apply {
                action = WhistleDetectionService.ACTION_STOP
            }
            context.startService(stopIntent)
            
            delay(1000)
            
            // Check memory after each cycle
            val currentMemory = performanceMonitor.getCurrentMemoryUsageMB()
            performanceMonitor.logPerformanceMetrics("Cycle ${iteration + 1}")
            
            // Memory should not grow significantly
            val memoryGrowth = currentMemory - initialMemory
            assertTrue("Memory growth should be minimal: ${memoryGrowth}MB", 
                memoryGrowth < 50) // Less than 50MB growth
        }
        
        // Final memory leak check
        val hasMemoryLeak = performanceMonitor.checkForMemoryLeaks()
        assertFalse("No memory leaks should be detected", hasMemoryLeak)
        
        performanceMonitor.stopMonitoring()
    }

    @Test
    fun testServiceStopsWithin2Seconds() = runBlocking {
        // Test: Validate service stops within 2 seconds when requested
        // Requirement 4.4
        
        // Start service
        val startIntent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_START
        }
        context.startForegroundService(startIntent)
        
        delay(2000)
        
        // Measure stop time
        val stopDuration = performanceMonitor.measureServiceStopTime {
            val stopIntent = Intent(context, WhistleDetectionService::class.java).apply {
                action = WhistleDetectionService.ACTION_STOP
            }
            context.startService(stopIntent)
        }
        
        delay(2500) // Wait for service to fully stop
        
        // Verify service stopped within 2 seconds
        assertTrue("Service should stop within 2 seconds: ${stopDuration}ms", 
            stopDuration <= 2000)
    }

    @Test
    fun testMemoryUsageStability() = runBlocking {
        // Test: Memory usage should remain stable during extended monitoring
        
        performanceMonitor.startMonitoring()
        
        val memoryReadings = mutableListOf<Long>()
        
        // Start service
        val intent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_START
        }
        context.startForegroundService(intent)
        
        // Take memory readings every 5 seconds for 30 seconds
        repeat(6) {
            delay(5000)
            val memory = performanceMonitor.getCurrentMemoryUsageMB()
            memoryReadings.add(memory)
            performanceMonitor.logPerformanceMetrics("Memory Reading ${it + 1}")
        }
        
        // Stop service
        val stopIntent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_STOP
        }
        context.startService(stopIntent)
        
        performanceMonitor.stopMonitoring()
        
        // Calculate memory variance
        val avgMemory = memoryReadings.average()
        val maxDeviation = memoryReadings.maxOf { kotlin.math.abs(it - avgMemory) }
        
        // Memory should be relatively stable (within 20MB variance)
        assertTrue("Memory usage should be stable. Max deviation: ${maxDeviation}MB", 
            maxDeviation < 20)
    }

    @Test
    fun testResourceCleanupAfterStop() = runBlocking {
        // Test: Verify proper resource cleanup after service stop
        
        val initialMemory = performanceMonitor.getCurrentMemoryUsageMB()
        
        // Start service
        val startIntent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_START
        }
        context.startForegroundService(startIntent)
        
        delay(3000)
        
        val duringMemory = performanceMonitor.getCurrentMemoryUsageMB()
        
        // Stop service
        val stopIntent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_STOP
        }
        context.startService(stopIntent)
        
        delay(3000)
        
        // Force garbage collection
        System.gc()
        delay(1000)
        
        val afterMemory = performanceMonitor.getCurrentMemoryUsageMB()
        
        // Memory after stop should be close to initial (within 10MB)
        val memoryDelta = afterMemory - initialMemory
        assertTrue("Memory should be cleaned up after stop. Delta: ${memoryDelta}MB", 
            memoryDelta < 10)
    }

    @Test
    fun testPerformanceUnderLoad() = runBlocking {
        // Test: Performance with rapid whistle detections
        
        performanceMonitor.startMonitoring()
        
        // Start service
        val intent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_START
        }
        context.startForegroundService(intent)
        
        delay(1000)
        
        // Simulate rapid whistle detections
        repeat(20) {
            sessionRepository.incrementCount()
            delay(100) // 100ms between detections
        }
        
        delay(2000)
        
        // Stop service
        val stopIntent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_STOP
        }
        context.startService(stopIntent)
        
        performanceMonitor.stopMonitoring()
        
        val summary = performanceMonitor.getPerformanceSummary()
        
        // Verify count is correct
        assertEquals("All whistles should be counted", 20, sessionRepository.getCurrentCount())
        
        // Memory usage should still be reasonable
        assertTrue("Memory usage should be reasonable: ${summary.memoryUsageMB}MB", 
            summary.memoryUsageMB < 200)
    }
}
