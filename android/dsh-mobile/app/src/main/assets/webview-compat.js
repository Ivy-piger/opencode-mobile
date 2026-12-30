(function () {
  'use strict';

  function define(target, name, value) {
    if (!target || typeof target[name] === 'function') return;
    try {
      Object.defineProperty(target, name, {
        value: value,
        configurable: true,
        writable: true,
      });
    } catch (_) {
      try {
        target[name] = value;
      } catch (_) {
        // The browser does not allow this API to be replaced.
      }
    }
  }

  function makeDOMException(message, name) {
    try {
      return new DOMException(message, name);
    } catch (_) {
      var error = new Error(message);
      error.name = name;
      return error;
    }
  }

  function abortReason(signal) {
    if (signal && typeof signal.reason !== 'undefined') return signal.reason;
    return makeDOMException('This operation was aborted', 'AbortError');
  }

  // Promise.withResolvers / Promise.try / Promise.any
  define(Promise, 'withResolvers', function () {
    var Constructor = this;
    var resolve;
    var reject;
    var promise = new Constructor(function (res, rej) {
      resolve = res;
      reject = rej;
    });
    return { promise: promise, resolve: resolve, reject: reject };
  });

  define(Promise, 'try', function (callback) {
    var Constructor = this;
    var args = Array.prototype.slice.call(arguments, 1);
    return new Constructor(function (resolve) {
      resolve(callback.apply(undefined, args));
    });
  });

  define(Promise, 'any', function (iterable) {
    var Constructor = this;
    return new Constructor(function (resolve, reject) {
      var items;
      try {
        items = Array.from(iterable);
      } catch (error) {
        reject(error);
        return;
      }
      if (items.length === 0) {
        var emptyError = new Error('All promises were rejected');
        emptyError.name = 'AggregateError';
        emptyError.errors = [];
        reject(emptyError);
        return;
      }
      var remaining = items.length;
      var errors = new Array(items.length);
      items.forEach(function (item, index) {
        Constructor.resolve(item).then(resolve, function (error) {
          errors[index] = error;
          remaining -= 1;
          if (remaining === 0) {
            var aggregate = new Error('All promises were rejected');
            aggregate.name = 'AggregateError';
            aggregate.errors = errors;
            reject(aggregate);
          }
        });
      });
    });
  });

  // AbortSignal.any / AbortSignal.timeout
  if (typeof AbortSignal !== 'undefined' && typeof AbortController !== 'undefined') {
    define(AbortSignal, 'any', function (signals) {
      var list = Array.prototype.slice.call(signals || []);
      var controller = new AbortController();
      for (var i = 0; i < list.length; i += 1) {
        if (!list[i] || typeof list[i].aborted !== 'boolean') {
          throw new TypeError('AbortSignal.any requires AbortSignal instances');
        }
        if (list[i].aborted) {
          controller.abort(abortReason(list[i]));
          return controller.signal;
        }
      }
      for (var j = 0; j < list.length; j += 1) {
        (function (signal) {
          signal.addEventListener('abort', function () {
            if (!controller.signal.aborted) controller.abort(abortReason(signal));
          }, { once: true });
        })(list[j]);
      }
      return controller.signal;
    });

    define(AbortSignal, 'timeout', function (milliseconds) {
      var controller = new AbortController();
      var delay = Number(milliseconds) || 0;
      setTimeout(function () {
        if (!controller.signal.aborted) {
          controller.abort(makeDOMException('The operation was aborted due to timeout', 'TimeoutError'));
        }
      }, delay);
      return controller.signal;
    });
  }

  // URL.canParse / URL.parse
  if (typeof URL !== 'undefined') {
    define(URL, 'canParse', function (input, base) {
      try {
        if (typeof base === 'undefined') new URL(input);
        else new URL(input, base);
        return true;
      } catch (_) {
        return false;
      }
    });

    define(URL, 'parse', function (input, base) {
      try {
        if (typeof base === 'undefined') return new URL(input);
        return new URL(input, base);
      } catch (_) {
        return null;
      }
    });
  }

  define(RegExp, 'escape', function (input) {
    if (typeof input !== 'string') throw new TypeError('RegExp.escape requires a string');
    var whitespace = {
      '\f': '\\f',
      '\n': '\\n',
      '\r': '\\r',
      '\t': '\\t',
      '\v': '\\v',
      '\u0085': '\\u0085',
      '\u2028': '\\u2028',
      '\u2029': '\\u2029',
      ' ': '\\x20',
    };
    return input.replace(/[\\^$.*+?()[\]{}|/]/g, '\\$&').replace(/[\f\n\r\t\v\u0085\u2028\u2029 ]/g, function (character) {
      return whitespace[character];
    });
  });

  // structuredClone fallback for older WebViews.
  define(window, 'structuredClone', function structuredClone(value) {
    var seen = [];
    function clone(input) {
      if (input === null || typeof input !== 'object') return input;
      for (var i = 0; i < seen.length; i += 1) {
        if (seen[i].source === input) return seen[i].target;
      }
      var output;
      if (input instanceof Date) return new Date(input.getTime());
      if (input instanceof RegExp) return new RegExp(input.source, input.flags);
      if (typeof ArrayBuffer !== 'undefined' && input instanceof ArrayBuffer) return input.slice(0);
      if (typeof ArrayBuffer !== 'undefined' && ArrayBuffer.isView(input)) {
        if (input instanceof DataView) return new DataView(clone(input.buffer), input.byteOffset, input.byteLength);
        return new input.constructor(clone(input.buffer), input.byteOffset, input.length);
      }
      if (typeof Map !== 'undefined' && input instanceof Map) {
        output = new Map();
        seen.push({ source: input, target: output });
        input.forEach(function (mapValue, mapKey) {
          output.set(clone(mapKey), clone(mapValue));
        });
        return output;
      }
      if (typeof Set !== 'undefined' && input instanceof Set) {
        output = new Set();
        seen.push({ source: input, target: output });
        input.forEach(function (setValue) { output.add(clone(setValue)); });
        return output;
      }
      output = Array.isArray(input) ? new Array(input.length) : {};
      seen.push({ source: input, target: output });
      Object.keys(input).forEach(function (key) { output[key] = clone(input[key]); });
      return output;
    }
    try {
      return clone(value);
    } catch (error) {
      throw makeDOMException(error && error.message ? error.message : 'Could not clone value', 'DataCloneError');
    }
  });

  // requestIdleCallback / cancelIdleCallback
  define(window, 'requestIdleCallback', function (callback) {
    return setTimeout(function () {
      var start = Date.now();
      callback({
        didTimeout: false,
        timeRemaining: function () { return Math.max(0, 50 - (Date.now() - start)); },
      });
    }, 1);
  });
  define(window, 'cancelIdleCallback', function (id) { clearTimeout(id); });

  // Small, widely used ES2022+ array/string/object helpers.
  define(Array.prototype, 'at', function (index) {
    var length = this.length >>> 0;
    var relative = Number(index) || 0;
    var actual = relative >= 0 ? relative : length + relative;
    return actual < 0 || actual >= length ? undefined : this[actual];
  });
  define(String.prototype, 'at', function (index) {
    var value = String(this);
    var length = value.length;
    var relative = Number(index) || 0;
    var actual = relative >= 0 ? relative : length + relative;
    return actual < 0 || actual >= length ? undefined : value.charAt(actual);
  });
  define(Object, 'hasOwn', function (object, key) {
    return object != null && Object.prototype.hasOwnProperty.call(object, key);
  });
  define(Array.prototype, 'findLast', function (predicate, thisArg) {
    for (var i = this.length - 1; i >= 0; i -= 1) {
      if (predicate.call(thisArg, this[i], i, this)) return this[i];
    }
    return undefined;
  });
  define(Array.prototype, 'findLastIndex', function (predicate, thisArg) {
    for (var i = this.length - 1; i >= 0; i -= 1) {
      if (predicate.call(thisArg, this[i], i, this)) return i;
    }
    return -1;
  });
  define(Array.prototype, 'toReversed', function () {
    return Array.from(this).reverse();
  });
  define(Array.prototype, 'toSorted', function (compareFn) {
    return Array.from(this).sort(compareFn);
  });
  define(Array.prototype, 'toSpliced', function () {
    var copy = Array.from(this);
    copy.splice.apply(copy, arguments);
    return copy;
  });
  define(Array.prototype, 'with', function (index, value) {
    var copy = Array.from(this);
    var length = copy.length;
    var actual = Number(index) || 0;
    if (actual < 0) actual += length;
    if (actual < 0 || actual >= length) throw new RangeError('Invalid index');
    copy[actual] = value;
    return copy;
  });

  // String helpers (Chrome 85 / 111)
  define(String.prototype, 'replaceAll', function (search, replacement) {
    if (search instanceof RegExp) {
      throw new TypeError('String.prototype.replaceAll cannot be called with a RegExp');
    }
    return String(this).split(String(search)).join(String(replacement));
  });

  function wellFormed(value) {
    var input = String(value);
    var output = '';
    for (var i = 0; i < input.length; i += 1) {
      var code = input.charCodeAt(i);
      if (code >= 0xD800 && code <= 0xDBFF) {
        var next = i + 1 < input.length ? input.charCodeAt(i + 1) : 0;
        if (next >= 0xDC00 && next <= 0xDFFF) {
          output += input.charAt(i) + input.charAt(i + 1);
          i += 1;
        } else {
          output += '\uFFFD';
        }
      } else if (code >= 0xDC00 && code <= 0xDFFF) {
        output += '\uFFFD';
      } else {
        output += input.charAt(i);
      }
    }
    return output;
  }
  define(String.prototype, 'toWellFormed', function () { return wellFormed(this); });
  define(String.prototype, 'isWellFormed', function () { return wellFormed(this) === String(this); });

  // Intl.Segmenter is constructed at module scope by the chat UI (Chrome 87+).
  if (typeof Intl !== 'undefined' && typeof Intl.Segmenter !== 'function') {
    Intl.Segmenter = function (locales, options) {
      var granularity = options && options.granularity ? options.granularity : 'grapheme';
      this.resolvedOptions = function () {
        return { locale: 'en', granularity: granularity };
      };
      this.segment = function (input) {
        var text = String(input);
        var parts = [];
        var pattern = granularity === 'word'
          ? /(\s+|[A-Za-z0-9_]+|[^A-Za-z0-9_\s]+)/g
          : null;
        if (pattern) {
          var match;
          while ((match = pattern.exec(text)) !== null) {
            parts.push({
              segment: match[0],
              index: match.index,
              input: text,
              isWordLike: /^[A-Za-z0-9_]+$/.test(match[0]),
            });
          }
        } else {
          var characters = Array.from(text);
          var offset = 0;
          characters.forEach(function (character) {
            parts.push({ segment: character, index: offset, input: text, isWordLike: undefined });
            offset += character.length;
          });
        }
        return {
          containing: function (position) {
            for (var i = 0; i < parts.length; i += 1) {
              var part = parts[i];
              if (position >= part.index && position < part.index + part.segment.length) return part;
            }
            return undefined;
          },
          [Symbol.iterator]: function () { return parts[Symbol.iterator](); },
        };
      };
    };
  }

  // WeakRef / FinalizationRegistry (Chrome 84+); holding a strong reference is a valid fallback.
  if (typeof window.WeakRef !== 'function') {
    window.WeakRef = function (target) { this._target = target; };
    window.WeakRef.prototype.deref = function () { return this._target; };
  }
  if (typeof window.FinalizationRegistry !== 'function') {
    window.FinalizationRegistry = function () {};
    window.FinalizationRegistry.prototype.register = function () {};
    window.FinalizationRegistry.prototype.unregister = function () { return false; };
  }

  if (typeof Array.fromAsync !== 'function') {
    define(Array, 'fromAsync', function (iterable) {
      var items = Array.from(iterable);
      return Promise.all(items).then(function (values) {
        if (typeof this === 'function' && this !== Array) return new this(values);
        return values;
      }.bind(this));
    });
  }
  define(Error, 'isError', function (value) {
    return value instanceof Error || Object.prototype.toString.call(value) === '[object Error]';
  });

  if (typeof Intl !== 'undefined' && typeof Intl.ListFormat !== 'function') {
    Intl.ListFormat = function () {
      this.format = function (items) { return Array.from(items).join(', '); };
    };
  }
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID !== 'function' && typeof crypto.getRandomValues === 'function') {
    define(crypto, 'randomUUID', function () {
      var bytes = new Uint8Array(16);
      crypto.getRandomValues(bytes);
      bytes[6] = (bytes[6] & 0x0F) | 0x40;
      bytes[8] = (bytes[8] & 0x3F) | 0x80;
      var hex = '';
      for (var i = 0; i < bytes.length; i += 1) hex += ('0' + bytes[i].toString(16)).slice(-2);
      return hex.slice(0, 8) + '-' + hex.slice(8, 12) + '-' + hex.slice(12, 16) + '-' + hex.slice(16, 20) + '-' + hex.slice(20);
    });
  }

  // Object.groupBy / Map.groupBy
  define(Object, 'groupBy', function (items, callback) {
    var result = Object.create(null);
    Array.from(items).forEach(function (item, index) {
      var key = callback(item, index);
      var property = typeof key === 'symbol' ? key : String(key);
      if (!Object.prototype.hasOwnProperty.call(result, property)) {
        Object.defineProperty(result, property, {
          value: [], enumerable: true, configurable: true, writable: true,
        });
      }
      result[property].push(item);
    });
    return result;
  });
  define(Map, 'groupBy', function (items, callback) {
    var result = new Map();
    Array.from(items).forEach(function (item, index) {
      var key = callback(item, index);
      if (!result.has(key)) result.set(key, []);
      result.get(key).push(item);
    });
    return result;
  });

  // Set methods (Chrome 122+)
  function setValues(other) {
    if (other == null) throw new TypeError('A set-like value is required');
    if (typeof other.forEach === 'function') {
      var values = [];
      other.forEach(function (value) { values.push(value); });
      return values;
    }
    if (typeof other[Symbol.iterator] === 'function') return Array.from(other);
    throw new TypeError('A set-like value is required');
  }
  function setHas(other, value) {
    return typeof other.has === 'function' ? other.has(value) : setValues(other).indexOf(value) !== -1;
  }
  if (typeof Set !== 'undefined') {
    define(Set.prototype, 'union', function (other) {
      var result = new Set(this);
      setValues(other).forEach(function (value) { result.add(value); });
      return result;
    });
    define(Set.prototype, 'intersection', function (other) {
      var result = new Set();
      this.forEach(function (value) { if (setHas(other, value)) result.add(value); });
      return result;
    });
    define(Set.prototype, 'difference', function (other) {
      var result = new Set();
      this.forEach(function (value) { if (!setHas(other, value)) result.add(value); });
      return result;
    });
    define(Set.prototype, 'symmetricDifference', function (other) {
      var result = new Set(this);
      setValues(other).forEach(function (value) {
        if (result.has(value)) result.delete(value);
        else result.add(value);
      });
      return result;
    });
    define(Set.prototype, 'isSubsetOf', function (other) {
      var result = true;
      this.forEach(function (value) { if (!setHas(other, value)) result = false; });
      return result;
    });
    define(Set.prototype, 'isSupersetOf', function (other) {
      var self = this;
      var result = true;
      setValues(other).forEach(function (value) { if (!self.has(value)) result = false; });
      return result;
    });
    define(Set.prototype, 'isDisjointFrom', function (other) {
      var result = true;
      this.forEach(function (value) { if (setHas(other, value)) result = false; });
      return result;
    });
  }

  // Uint8Array base64/hex helpers (Chrome 140+)
  if (typeof Uint8Array !== 'undefined' && typeof atob === 'function' && typeof btoa === 'function') {
    define(Uint8Array, 'fromBase64', function (value, options) {
      var text = String(value).replace(/\s+/g, '');
      var alphabet = options && options.alphabet;
      if (alphabet === 'base64url') text = text.replace(/-/g, '+').replace(/_/g, '/');
      while (text.length % 4 !== 0) text += '=';
      var binary = atob(text);
      var output = new Uint8Array(binary.length);
      for (var i = 0; i < binary.length; i += 1) output[i] = binary.charCodeAt(i);
      return output;
    });
    define(Uint8Array, 'fromHex', function (value) {
      var text = String(value).replace(/\s+/g, '');
      if (text.length % 2 !== 0) throw new SyntaxError('Invalid hex string');
      var output = new Uint8Array(text.length / 2);
      for (var i = 0; i < output.length; i += 1) {
        output[i] = parseInt(text.slice(i * 2, i * 2 + 2), 16);
      }
      return output;
    });
    define(Uint8Array.prototype, 'toBase64', function (options) {
      var binary = '';
      for (var i = 0; i < this.length; i += 1) binary += String.fromCharCode(this[i]);
      var text = btoa(binary);
      if (options && options.alphabet === 'base64url') text = text.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
      return text;
    });
    define(Uint8Array.prototype, 'toHex', function () {
      var output = '';
      for (var i = 0; i < this.length; i += 1) output += ('0' + this[i].toString(16)).slice(-2);
      return output;
    });
  }

  // Collect startup errors so the Android shell can explain a blank page to the user.
  try {
    if (!Array.isArray(window.__dshMobileErrors)) window.__dshMobileErrors = [];
    window.addEventListener('error', function (event) {
      var message = event && event.message ? event.message : 'Script error';
      if (event && event.error && event.error.stack) {
        message += ' @ ' + String(event.error.stack).split('\n')[0];
      }
      if (window.__dshMobileErrors.length < 20) window.__dshMobileErrors.push(String(message).slice(0, 500));
    }, true);
    window.addEventListener('unhandledrejection', function (event) {
      var reason = event ? event.reason : 'Unhandled rejection';
      var message = reason && reason.message ? reason.message : String(reason);
      if (reason && reason.stack) message += ' @ ' + String(reason.stack).split('\n')[0];
      if (window.__dshMobileErrors.length < 20) window.__dshMobileErrors.push(String(message).slice(0, 500));
    });
    if (window.console && typeof window.console.error === 'function') {
      var originalConsoleError = window.console.error;
      window.console.error = function () {
        try {
          if (window.__dshMobileErrors.length < 20) {
            window.__dshMobileErrors.push(Array.prototype.slice.call(arguments).map(function (item) {
              if (item && item.message) return item.message;
              return String(item);
            }).join(' ').slice(0, 500));
          }
        } catch (_) {
          // Never let diagnostics break the page.
        }
        return originalConsoleError.apply(window.console, arguments);
      };
    }
  } catch (_) {
    // Diagnostics are best-effort only.
  }
})();

/*
 * Some Android WebViews (observed on vivo and Huawei) resolve the initial
 * containing block to 0x0 even though window.innerHeight/innerWidth are
 * correct. DSH uses html, body, #root { height: 100% }, so the whole app sees a
 * zero-height root and paints nothing. Drive the root from the real CSS-pixel
 * height instead; the page's own 100% chain then fills the screen.
 */
(function () {
  var scheduled = false;
  function applyLayoutHeight() {
    scheduled = false;
    var root = document.documentElement;
    if (!root) return;
    var height = window.innerHeight || (window.visualViewport && window.visualViewport.height) || 0;
    if (height > 0) root.style.setProperty('height', height + 'px', 'important');
  }
  function scheduleLayoutHeight() {
    if (scheduled) return;
    scheduled = true;
    if (typeof window.requestAnimationFrame === 'function') window.requestAnimationFrame(applyLayoutHeight);
    else setTimeout(applyLayoutHeight, 16);
  }
  applyLayoutHeight();
  window.addEventListener('resize', scheduleLayoutHeight);
  window.addEventListener('orientationchange', function () { setTimeout(scheduleLayoutHeight, 200); });
  document.addEventListener('DOMContentLoaded', scheduleLayoutHeight);
  window.addEventListener('load', scheduleLayoutHeight);
  setTimeout(scheduleLayoutHeight, 300);
  setTimeout(scheduleLayoutHeight, 1000);
})();
