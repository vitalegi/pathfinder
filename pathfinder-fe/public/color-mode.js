// Applica il tema scuro prima dell'avvio dell'app, con la stessa regola di useDark (VueUse) che Nuxt UI usa dopo:
// preferenza salvata ("light", "dark") oppure "auto", che segue il sistema operativo.
;(function () {
  var stored = null
  try {
    stored = localStorage.getItem('vueuse-color-scheme')
  } catch {
    // storage non disponibile (es. navigazione privata): vale il sistema
  }
  var dark =
    stored === 'dark' ||
    (stored !== 'light' && window.matchMedia('(prefers-color-scheme: dark)').matches)
  if (dark) document.documentElement.classList.add('dark')
})()
