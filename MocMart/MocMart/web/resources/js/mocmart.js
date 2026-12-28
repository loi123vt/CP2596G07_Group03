(function () {
  function addDismissButtons() {
    document.querySelectorAll(".mm-msg-list li").forEach(function (message) {
      if (message.classList.contains("mm-message-success") || message.querySelector(".mm-message-success")) {
        message.classList.add("mm-toast-success");
      } else if (message.classList.contains("mm-message-warning") || message.querySelector(".mm-message-warning")) {
        message.classList.add("mm-toast-warning");
      } else if (message.classList.contains("mm-message-error") || message.querySelector(".mm-message-error")) {
        message.classList.add("mm-toast-error");
      }

      if (message.querySelector(".mm-message-dismiss")) return;

      var closeButton = document.createElement("button");
      closeButton.type = "button";
      closeButton.className = "mm-message-dismiss";
      closeButton.setAttribute("aria-label", "Dismiss notification");
      closeButton.textContent = "\u00D7";
      message.appendChild(closeButton);
    });
  }

  function initializeBannerSliders() {
    document.querySelectorAll(".mm-slider").forEach(function (slider) {
      if (slider.dataset.mmInitialized) return;

      var track = slider.querySelector(".mm-track");
      var dots = slider.querySelector(".mm-dots");
      if (!track || !dots) return;

      var slides = Array.prototype.slice.call(track.children);
      if (slides.length === 0) {
        slider.hidden = true;
        return;
      }

      slider.dataset.mmInitialized = "true";
      if (slides.length < 2) {
        dots.hidden = true;
        return;
      }

      var current = 0;
      var timer = null;
      var reduceMotion = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
      var buttons = slides.map(function (_slide, index) {
        var button = document.createElement("button");
        button.type = "button";
        button.setAttribute("aria-label", "Show banner " + (index + 1));
        button.addEventListener("click", function () {
          goTo(index);
          start();
        });
        dots.appendChild(button);
        return button;
      });

      function goTo(index) {
        current = (index + slides.length) % slides.length;
        track.style.transform = "translateX(-" + (current * 100) + "%)";
        buttons.forEach(function (button, buttonIndex) {
          button.classList.toggle("on", buttonIndex === current);
          if (buttonIndex === current) {
            button.setAttribute("aria-current", "true");
          } else {
            button.removeAttribute("aria-current");
          }
        });
      }

      function stop() {
        if (timer !== null) {
          window.clearInterval(timer);
          timer = null;
        }
      }

      function start() {
        stop();
        if (reduceMotion) return;
        timer = window.setInterval(function () {
          goTo(current + 1);
        }, 3000);
      }

      goTo(0);
      start();
    });
  }

  document.addEventListener("click", function (event) {
    var closeButton = event.target.closest ? event.target.closest(".mm-message-dismiss") : null;
    if (closeButton) closeButton.parentElement.remove();
  });

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", function () {
      addDismissButtons();
      initializeBannerSliders();
    });
  } else {
    addDismissButtons();
    initializeBannerSliders();
  }

  if (window.jsf && window.jsf.ajax) {
    window.jsf.ajax.addOnEvent(function (event) {
      if (event.status === "success") {
        addDismissButtons();
        initializeBannerSliders();
      }
    });
  }

  if (window.MutationObserver) {
    new MutationObserver(addDismissButtons).observe(document.documentElement, {
      childList: true,
      subtree: true
    });
  }
})();
