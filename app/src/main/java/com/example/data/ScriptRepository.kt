package com.example.data

import kotlinx.coroutines.flow.Flow

class ScriptRepository(private val scriptDao: ScriptDao) {
    val allScripts: Flow<List<Script>> = scriptDao.getAllScripts()

    suspend fun getScriptById(id: Int): Script? {
        return scriptDao.getScriptById(id)
    }

    suspend fun insertScript(script: Script): Long {
        return scriptDao.insertScript(script)
    }

    suspend fun updateScript(script: Script) {
        scriptDao.updateScript(script)
    }

    suspend fun deleteScript(script: Script) {
        scriptDao.deleteScript(script)
    }
}
