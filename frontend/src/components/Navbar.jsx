import { NavLink } from 'react-router-dom';
import { BookOpen, Code2, Info, Settings, ShieldCheck } from 'lucide-react';

const links = [
  { to: '/', label: 'Analyze', icon: Code2 },
  { to: '/rules', label: 'Rules', icon: BookOpen },
  { to: '/about', label: 'About', icon: Info },
];

function Navbar({ onOpenSettings }) {
  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white">
      <div className="mx-auto flex h-14 max-w-[1600px] items-center gap-3 px-3 sm:gap-8 sm:px-6">
        <NavLink to="/" className="flex items-center gap-2.5">
          <span className="flex h-8 w-8 items-center justify-center rounded-md bg-blue-600 text-white">
            <ShieldCheck size={18} aria-hidden="true" />
          </span>
          <span className="leading-tight">
            <span className="block text-[15px] font-semibold text-slate-900">CodeGuard</span>
            <span className="hidden text-[11px] text-slate-500 sm:block">Java Static Code Analysis</span>
          </span>
        </NavLink>

        <nav className="flex items-center gap-1" aria-label="Main navigation">
          {links.map(({ to, label, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              aria-label={label}
              end={to === '/'}
              className={({ isActive }) => `flex items-center gap-1.5 rounded-md px-2 py-1.5 text-sm sm:px-3 font-medium ${
                isActive ? 'bg-blue-50 text-blue-700' : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
              }`}
            >
              <Icon size={15} aria-hidden="true" />
              <span className="hidden sm:inline">{label}</span>
            </NavLink>
          ))}
        </nav>

        <button
          type="button"
          onClick={onOpenSettings}
          aria-label="Settings"
          className="ml-auto flex items-center gap-1.5 rounded-md border border-slate-200 px-2 py-1.5 sm:px-3 text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          <Settings size={15} aria-hidden="true" />
          <span className="hidden sm:inline">Settings</span>
        </button>
      </div>
    </header>
  );
}

export default Navbar;
