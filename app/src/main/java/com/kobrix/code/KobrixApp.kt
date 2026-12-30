package com.kobrix.code

import android.app.Application
import com.kobrix.code.core.storage.ProviderCatalogRepository
import com.kobrix.code.engine.AgentHarness
import com.kobrix.code.engine.McpClient
import com.kobrix.code.engine.WorkspaceManager
import com.kobrix.code.engine.backup.BackupManager
import com.kobrix.code.engine.browser.BrowserController
import com.kobrix.code.engine.opencode.OpenCodeServerClient
import com.kobrix.code.engine.sandbox.PRootSandboxManager
import com.kobrix.code.engine.ssh.SshManager

class KobrixApp : Application() {

    lateinit var catalogRepo: ProviderCatalogRepository
        private set

    lateinit var workspaceManager: WorkspaceManager
        private set

    lateinit var sandboxManager: PRootSandboxManager
        private set

    lateinit var sshManager: SshManager
        private set

    lateinit var openCodeClient: OpenCodeServerClient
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
        sandboxManager = PRootSandboxManager(this)
        sshManager = SshManager()
        openCodeClient = OpenCodeServerClient()
        mcpClient = McpClient()
        browserController = BrowserController(this, catalogRepo, workspaceManager)
        backupManager = BackupManager(this, catalogRepo)
        agentHarness = AgentHarness(
            this,
            catalogRepo,
            workspaceManager,
            sandboxManager,
            sshManager,
            openCodeClient,
            mcpClient,
            browserController
        )
    }

    companion object {
        @Volatile
        lateinit var instance: KobrixApp
            private set
    }
}
