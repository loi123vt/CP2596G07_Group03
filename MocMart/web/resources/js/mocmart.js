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

  document.addEventListener("click", function (event) {
    var closeButton = event.target.closest ? event.target.closest(".mm-message-dismiss") : null;
    if (closeButton) closeButton.parentElement.remove();
  });

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", addDismissButtons);
  } else {
    addDismissButtons();
  }

  if (window.jsf && window.jsf.ajax) {
    window.jsf.ajax.addOnEvent(function (event) {
      if (event.status === "success") addDismissButtons();
    });
  }

  if (window.MutationObserver) {
    new MutationObserver(addDismissButtons).observe(document.documentElement, {
      childList: true,
      subtree: true
    });
  }
})();
