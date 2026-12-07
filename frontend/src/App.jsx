import { useState } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import Navbar from './components/Navbar';
import SettingsDialog from './components/SettingsDialog';
import Analyzer from './pages/Analyzer';
import Rules from './pages/Rules';
import About from './pages/About';
import { examples } from './data/examples';
import { loadSettings, saveSettings } from './utils/settings';

function App() {
  const [settings, setSettings] = useState(loadSettings);
  const [settingsOpen, setSettingsOpen] = useState(false);
  // The workspace lives here so the code and results stay when switching pages
  const [workspace, setWorkspace] = useState({ filename: examples[0].filename, sourceCode: examples[0].code });
  const [analysis, setAnalysis] = useState(null);

  function handleSaveSettings(newSettings) {
    setSettings(newSettings);
    saveSettings(newSettings);
    setSettingsOpen(false);
  }

  return (
    <BrowserRouter>
      <div className="min-h-screen bg-slate-50 print:hidden">
        <Navbar onOpenSettings={() => setSettingsOpen(true)} />
        <Routes>
          <Route
            path="/"
            element={(
              <Analyzer
                settings={settings}
                workspace={workspace}
                setWorkspace={setWorkspace}
                analysis={analysis}
                setAnalysis={setAnalysis}
              />
            )}
          />
          <Route path="/rules" element={<Rules />} />
          <Route path="/about" element={<About />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </div>
      <SettingsDialog
        open={settingsOpen}
        settings={settings}
        onSave={handleSaveSettings}
        onClose={() => setSettingsOpen(false)}
      />
    </BrowserRouter>
  );
}

export default App;
