package com.kobrix.code

import android.app.Application
import com.kobrix.code.core.storage.ProviderCatalogRepository
import com.kobrix.code.engine.AgentHarness
import com.kobrix.code.engine.McpClient
import com.kobrix.code.engine.WorkspaceManager
import com.kobrix.code.engine.backup.BackupManager
import com.kobrix.code.engine.browser.BrowserController
import com.kobrix.code.engine.opencode.OpenCodeEngine
import com.kobrix.code.engine.runtime.AgentObservability
import com.kobrix.code.engine.runtime.ErrorRecovery
import com.kobrix.code.engine.runtime.ToolRegistry
import com.kobrix.code.engine.sandbox.BootstrapManager
import com.kobrix.code.engine.sandbox.PRootSandboxManager
import com.kobrix.code.engine.ssh.SshManager

class KobrixApp : Application() {

    lateinit var catalogRepo: ProviderCatalogRepository
        private set

    lateinit var workspaceManager: WorkspaceManager
        private set

    lateinit var bootstrapManager: BootstrapManager
        private set

    lateinit var sandboxManager: PRootSandboxManager
        private set

    lateinit var toolRegistry: ToolRegistry
        private set

    lateinit var errorRecovery: ErrorRecovery
        private set

    lateinit var observability: AgentObservability
        private set

    lateinit var openCodeEngine: OpenCodeEngine
        private set

    lateinit var sshManager: SshManager
        private set

    lateinit var mcpClient: McpClient
        private set

    lateinit var browserController: BrowserController
        private set

    lateinit var backupManager: BackupManager
        private set

    lateinit var agentHarness: AgentHarness
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        catalogRepo = ProviderCatalogRepository(this)
        workspaceManager = WorkspaceManager(this)
        bootstrapManager = BootstrapManager(this)
        sandboxManager = PRootSandboxManager(this)
        toolRegistry = ToolRegistry.createDefault(
            shellAvailable = { bootstrapManager.isReady() || sandboxManager.isUbuntuReady() || true },
            browserAvailable = { true },
            mcpAvailable = { catalogRepo.loadMcpServers().any { it.enabled } }
        )
        errorRecovery = ErrorRecovery()
        observability = AgentObservability()
        openCodeEngine = OpenCodeEngine(
            this,
            workspaceManager,
            bootstrapManager,
            sandboxManager
        )
        sshManager = SshManager()
        mcpClient = McpClient()
        browserController = BrowserController(this, catalogRepo, workspaceManager)
        backupManager = BackupManager(this, catalogRepo)
        agentHarness = AgentHarness(
            this,
            catalogRepo,
            workspaceManager,
            sandboxManager,
            sshManager,
            mcpClient,
            browserController
        )
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                com.kobrix.code.engine.core.KobrixAnalytics.reportCrashBlocking(catalogRepo, throwable)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
        runCatching {
            com.kobrix.code.engine.core.KobrixAnalytics.reportHistoricalAnrsIfOptedIn(this, catalogRepo)
        }
        runCatching {
            com.kobrix.code.engine.update.KobrixAppUpdater.schedulePeriodicCheck(this)
        }
    }

    companion object {
        @Volatile
        lateinit var instance: KobrixApp
            private set
    }
}
