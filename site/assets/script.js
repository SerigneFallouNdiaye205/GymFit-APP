(() => {
  "use strict";

  const entete = document.querySelector("[data-entete]");
  if (entete) {
    const majEntete = () => {
      entete.classList.toggle("entete--colle", window.scrollY > 12);
    };
    majEntete();
    window.addEventListener("scroll", majEntete, { passive: true });
  }

  const cibles = document.querySelectorAll("[data-reveal]");
  const mouvementReduit = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  if (mouvementReduit || !("IntersectionObserver" in window)) {
    cibles.forEach((cible) => cible.classList.add("est-visible"));
    return;
  }

  const observateur = new IntersectionObserver(
    (entrees) => {
      entrees.forEach((entree) => {
        if (entree.isIntersecting) {
          entree.target.classList.add("est-visible");
          observateur.unobserve(entree.target);
        }
      });
    },
    { rootMargin: "0px 0px -8% 0px", threshold: 0.08 }
  );

  cibles.forEach((cible, index) => {
    const parent = cible.parentElement;
    const memeRangee = parent
      ? Array.from(parent.children).filter((enfant) => enfant.hasAttribute("data-reveal"))
      : [];
    const rang = memeRangee.indexOf(cible);
    cible.style.transitionDelay = `${Math.min(Math.max(rang, 0), 5) * 55}ms`;
    if (rang < 0) {
      cible.style.transitionDelay = `${Math.min(index, 5) * 40}ms`;
    }
    observateur.observe(cible);
  });
})();
